package com.fitmate.execution.application;

import com.fitmate.common.BizException;
import com.fitmate.common.ErrorCode;
import com.fitmate.execution.domain.PhotoStoragePort;
import com.fitmate.execution.domain.SessionNote;
import com.fitmate.execution.domain.SessionNoteRepository;
import com.fitmate.execution.domain.SessionRepository;
import com.fitmate.execution.domain.WorkoutSession;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.util.ArrayList;
import java.util.List;
import java.util.Locale;
import java.util.Set;

/**
 * 训练笔记与照片（FR-16）。
 *
 * <p>规则：
 * <ul>
 *   <li>只能给自己的会话写笔记（403），会话不存在 404；</li>
 *   <li>笔记正文 ≤ 500 字，照片 ≤ 5 张 —— 上限写在领域常量里，DDL 与校验用同一份数字；</li>
 *   <li>照片**只登记 URL**：上传走 `/sessions/{id}/photos`（multipart），由存储端口落盘后返回 URL；
 *       拒绝客户端直接塞外链，否则前端可能把任意地址塞进来，静态资源变成开放代理。</li>
 *   <li>会话还没结束也可以先写笔记（练到一半记一句"今天状态差"是真实需求）。</li>
 * </ul>
 */
@Service
public class SessionNoteService {

    /** 允许的图片类型：手机相册里最常见三种，其余一律拒绝。 */
    private static final Set<String> ALLOWED_TYPES = Set.of("image/jpeg", "image/png", "image/webp");

    private static final int LIST_LIMIT = 20;

    private final SessionNoteRepository noteRepository;
    private final SessionRepository sessionRepository;
    private final PhotoStoragePort photoStorage;

    public SessionNoteService(SessionNoteRepository noteRepository,
                              SessionRepository sessionRepository,
                              PhotoStoragePort photoStorage) {
        this.noteRepository = noteRepository;
        this.sessionRepository = sessionRepository;
        this.photoStorage = photoStorage;
    }

    @Transactional(readOnly = true)
    public SessionNote get(Long memberId, Long sessionId) {
        requireOwnSession(memberId, sessionId);
        return noteRepository.findBySessionId(sessionId)
                .orElseGet(() -> SessionNote.empty(sessionId, memberId));
    }

    /**
     * 覆盖写入笔记正文与照片清单。
     *
     * <p>照片清单由前端整体提交（增删都在里面），避免"删除某张"还要单独的删除接口。
     */
    @Transactional
    public SessionNote save(Long memberId, Long sessionId, String note, List<String> photoUrls) {
        requireOwnSession(memberId, sessionId);

        String text = note == null ? null : note.trim();
        if (text != null && text.length() > SessionNote.MAX_NOTE) {
            throw new BizException(ErrorCode.PARAM_INVALID,
                    "笔记最多 " + SessionNote.MAX_NOTE + " 字，当前 " + text.length() + " 字");
        }
        List<String> urls = photoUrls == null ? List.of() : photoUrls.stream()
                .filter(u -> u != null && !u.isBlank())
                .map(String::trim)
                .toList();
        if (urls.size() > SessionNote.MAX_PHOTOS) {
            throw new BizException(ErrorCode.PARAM_INVALID, "最多 " + SessionNote.MAX_PHOTOS + " 张照片");
        }
        for (String url : urls) {
            if (url.length() > SessionNote.MAX_URL) {
                throw new BizException(ErrorCode.PARAM_INVALID, "照片地址过长：" + url);
            }
            if (!url.startsWith("/files/")) {
                throw new BizException(ErrorCode.PARAM_INVALID,
                        "照片必须先通过上传接口登记，不能直接引用外部地址：" + url);
            }
        }

        SessionNote existing = noteRepository.findBySessionId(sessionId)
                .orElseGet(() -> SessionNote.empty(sessionId, memberId));
        return noteRepository.save(new SessionNote(existing.id(), sessionId, memberId,
                text == null || text.isBlank() ? null : text, urls,
                existing.createdAt(), existing.updatedAt()));
    }

    /**
     * 上传一张照片并追加到笔记。
     *
     * @param contentType 客户端声明的类型；只做白名单校验，最终以扩展名落盘
     */
    @Transactional
    public SessionNote uploadPhoto(Long memberId, Long sessionId, String filename,
                                   String contentType, byte[] bytes) {
        requireOwnSession(memberId, sessionId);

        if (bytes == null || bytes.length == 0) {
            throw new BizException(ErrorCode.PARAM_INVALID, "文件为空");
        }
        if (bytes.length > PhotoStoragePort.MAX_BYTES) {
            throw new BizException(ErrorCode.PARAM_INVALID,
                    "照片不能超过 " + (PhotoStoragePort.MAX_BYTES / 1024 / 1024) + "MB");
        }
        String type = contentType == null ? "" : contentType.toLowerCase(Locale.ROOT);
        if (!ALLOWED_TYPES.contains(type)) {
            throw new BizException(ErrorCode.PARAM_INVALID, "只支持 JPG / PNG / WebP 图片");
        }

        if (!looksLikeImage(bytes, type)) {
            throw new BizException(ErrorCode.PARAM_INVALID,
                    "文件内容与声明的图片类型不符，只接受真实的 JPG / PNG / WebP");
        }

        String extension = switch (type) {
            case "image/png" -> PhotoStoragePort.PNG;
            case "image/webp" -> PhotoStoragePort.WEBP;
            default -> PhotoStoragePort.JPEG;
        };

        SessionNote existing = noteRepository.findBySessionId(sessionId)
                .orElseGet(() -> SessionNote.empty(sessionId, memberId));
        if (existing.photoUrls().size() >= SessionNote.MAX_PHOTOS) {
            throw new BizException(ErrorCode.CONFLICT, "最多 " + SessionNote.MAX_PHOTOS + " 张照片，请先删除一张");
        }

        String url = photoStorage.store(sessionId, extension, bytes);
        return noteRepository.appendPhoto(sessionId, memberId, url);
    }

    /**
     * 校验文件头（magic bytes）。
     *
     * <p>只看 Content-Type 是不够的：客户端可以把任意字节标成 `image/png`，
     * 落盘后由 `/files/**` 以 `image/png` 发出去 —— 这就是一条"限制绕过"的通道。
     * 这里按真实文件头判断，声明与内容不符直接 400。
     */
    private static boolean looksLikeImage(byte[] bytes, String type) {
        if (bytes == null || bytes.length < 12) {
            return false;
        }
        return switch (type) {
            case "image/png" -> matches(bytes, 0, new int[]{0x89, 0x50, 0x4E, 0x47});
            case "image/jpeg" -> matches(bytes, 0, new int[]{0xFF, 0xD8, 0xFF});
            case "image/webp" -> matches(bytes, 0, new int[]{0x52, 0x49, 0x46, 0x46})
                    && matches(bytes, 8, new int[]{0x57, 0x45, 0x42, 0x50});
            default -> false;
        };
    }

    private static boolean matches(byte[] bytes, int offset, int[] expected) {
        if (bytes.length < offset + expected.length) {
            return false;
        }
        for (int i = 0; i < expected.length; i++) {
            if ((bytes[offset + i] & 0xFF) != expected[i]) {
                return false;
            }
        }
        return true;
    }

    /** 我最近的笔记（按会话时间倒序），用于"训练日志"视图。 */
    @Transactional(readOnly = true)
    public List<SessionNote> listMine(Long memberId) {
        List<SessionNote> notes = new ArrayList<>(noteRepository.listByMember(memberId, LIST_LIMIT));
        notes.removeIf(SessionNote::isEmpty);
        return notes;
    }

    private void requireOwnSession(Long memberId, Long sessionId) {
        WorkoutSession session = sessionRepository.findById(sessionId)
                .orElseThrow(() -> new BizException(ErrorCode.NOT_FOUND, "会话不存在：" + sessionId));
        if (!session.memberId().equals(memberId)) {
            throw new BizException(ErrorCode.FORBIDDEN, "不能给他人会话写笔记");
        }
    }
}