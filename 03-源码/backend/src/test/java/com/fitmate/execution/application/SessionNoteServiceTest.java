package com.fitmate.execution.application;

import com.fitmate.common.BizException;
import com.fitmate.common.ErrorCode;
import com.fitmate.execution.domain.PhotoStoragePort;
import com.fitmate.execution.domain.SessionNote;
import com.fitmate.execution.domain.SessionNoteRepository;
import com.fitmate.execution.domain.SessionRepository;
import com.fitmate.execution.domain.SessionStatus;
import com.fitmate.execution.domain.WorkoutSession;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;

import java.time.LocalDateTime;
import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Optional;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertNotNull;
import static org.junit.jupiter.api.Assertions.assertNull;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;

/**
 * 训练笔记与照片的规则边界（FR-16）。
 *
 * <p>这一组用例守的是四类"花钱才能学到"的边界：
 * 别人的会话不能写、正文与张数上限、照片必须是本站登记的地址、会话没结束也能先写。
 */
class SessionNoteServiceTest {

    /** 真实 PNG 文件头（89 50 4E 47 0D 0A 1A 0A）：只信 Content-Type 的时代已经过去了。 */
    private static final byte[] PNG_BYTES = {
            (byte) 0x89, 'P', 'N', 'G', 0x0D, 0x0A, 0x1A, 0x0A, 0, 0, 0, 0x0D, 'I', 'H', 'D', 'R'};

    /** 真实 JPEG 文件头（FF D8 FF E0）。 */
    private static final byte[] JPEG_BYTES = {
            (byte) 0xFF, (byte) 0xD8, (byte) 0xFF, (byte) 0xE0, 0, 0x10, 'J', 'F', 'I', 'F', 0, 1, 1, 0, 0, 1};

    private static final Long MEMBER = 1L;
    private static final Long SESSION = 11L;

    private FakeNoteRepository notes;
    private FakeSessionRepository sessions;
    private FakePhotoStorage storage;
    private SessionNoteService service;

    @BeforeEach
    void setUp() {
        notes = new FakeNoteRepository();
        sessions = new FakeSessionRepository();
        storage = new FakePhotoStorage();
        service = new SessionNoteService(notes, sessions, storage);
    }

    @Test
    @DisplayName("没写过笔记时返回空对象而不是 404（「还没写」是正常状态）")
    void getReturnsEmptyWhenAbsent() {
        SessionNote note = service.get(MEMBER, SESSION);

        assertEquals(SESSION, note.sessionId());
        assertNull(note.note());
        assertTrue(note.photoUrls().isEmpty());
    }

    @Test
    @DisplayName("别人的会话：403；不存在：404")
    void rejectsForeignSession() {
        sessions.owner = 2L;

        assertEquals(ErrorCode.FORBIDDEN, assertThrows(BizException.class,
                () -> service.get(MEMBER, SESSION)).getErrorCode());

        sessions.exists = false;
        assertEquals(ErrorCode.NOT_FOUND, assertThrows(BizException.class,
                () -> service.get(MEMBER, SESSION)).getErrorCode());
    }

    @Test
    @DisplayName("正文超 500 字：400，并说出当前字数")
    void rejectsLongNote() {
        BizException e = assertThrows(BizException.class,
                () -> service.save(MEMBER, SESSION, "练".repeat(501), List.of()));

        assertEquals(ErrorCode.PARAM_INVALID, e.getErrorCode());
        assertTrue(e.getMessage().contains("501"));
    }

    @Test
    @DisplayName("照片超过 5 张：400")
    void rejectsTooManyPhotos() {
        List<String> urls = List.of("/files/a.jpg", "/files/b.jpg", "/files/c.jpg",
                "/files/d.jpg", "/files/e.jpg", "/files/f.jpg");

        assertEquals(ErrorCode.PARAM_INVALID, assertThrows(BizException.class,
                () -> service.save(MEMBER, SESSION, "腿练完有点抖", urls)).getErrorCode());
    }

    @Test
    @DisplayName("外部链接：400（否则静态资源会变成开放代理）")
    void rejectsExternalPhotoUrl() {
        BizException e = assertThrows(BizException.class,
                () -> service.save(MEMBER, SESSION, "看看这个", List.of("https://example.com/a.jpg")));

        assertEquals(ErrorCode.PARAM_INVALID, e.getErrorCode());
        assertTrue(e.getMessage().contains("上传接口"));
    }

    @Test
    @DisplayName("空白正文按「没写」处理，只留照片也算有效记录")
    void blankNoteBecomesNull() {
        SessionNote saved = service.save(MEMBER, SESSION, "   ", List.of("/files/a.jpg"));

        assertNull(saved.note());
        assertEquals(1, saved.photoUrls().size());
    }

    @Test
    @DisplayName("上传照片：类型白名单 + 大小上限 + 张数上限")
    void uploadValidatesTypeAndSize() {
        assertEquals(ErrorCode.PARAM_INVALID, assertThrows(BizException.class,
                () -> service.uploadPhoto(MEMBER, SESSION, "a.gif", "image/gif", new byte[]{1}))
                .getErrorCode());

        byte[] tooBig = new byte[(int) PhotoStoragePort.MAX_BYTES + 1];
        assertEquals(ErrorCode.PARAM_INVALID, assertThrows(BizException.class,
                () -> service.uploadPhoto(MEMBER, SESSION, "a.jpg", "image/jpeg", tooBig))
                .getErrorCode());

        assertEquals(ErrorCode.PARAM_INVALID, assertThrows(BizException.class,
                () -> service.uploadPhoto(MEMBER, SESSION, "a.jpg", "image/jpeg", new byte[0]))
                .getErrorCode());
    }

    @Test
    @DisplayName("上传成功：存储端口返回的 URL 追加进笔记，扩展名按类型推导")
    void uploadAppendsPhoto() {
        SessionNote note = service.uploadPhoto(MEMBER, SESSION, "IMG_0001.JPG", "image/png", PNG_BYTES);

        assertEquals(1, note.photoUrls().size());
        assertTrue(note.photoUrls().get(0).startsWith("/files/session-11/"));
        assertEquals("png", storage.lastExtension, "扩展名以 Content-Type 为准，不信文件名");
    }

    @Test
    @DisplayName("已有 5 张后再传：409（提示先删一张，而不是静默丢弃）")
    void uploadRejectsWhenFull() {
        notes.store = new SessionNote(1L, SESSION, MEMBER, "满 5 张",
                List.of("/files/1.jpg", "/files/2.jpg", "/files/3.jpg", "/files/4.jpg", "/files/5.jpg"),
                LocalDateTime.now(), LocalDateTime.now());

        assertEquals(ErrorCode.CONFLICT, assertThrows(BizException.class,
                () -> service.uploadPhoto(MEMBER, SESSION, "a.jpg", "image/jpeg", JPEG_BYTES))
                .getErrorCode());
    }

    @Test
    @DisplayName("文件头与声明类型不符：400（防「任意字节标成图片」绕过）")
    void rejectsFakeImage() {
        assertEquals(ErrorCode.PARAM_INVALID, assertThrows(BizException.class,
                () -> service.uploadPhoto(MEMBER, SESSION, "a.jpg", "image/jpeg", PNG_BYTES))
                .getErrorCode(), "PNG 的内容不能冒充 JPEG");

        byte[] html = "<html><script>alert(1)</script></html>".getBytes(java.nio.charset.StandardCharsets.UTF_8);
        assertEquals(ErrorCode.PARAM_INVALID, assertThrows(BizException.class,
                () -> service.uploadPhoto(MEMBER, SESSION, "a.png", "image/png", html))
                .getErrorCode(), "HTML 冒充图片必须被拒");
    }

    @Test
    @DisplayName("会话没结束也能写笔记（练到一半记一句是真实需求）")
    void allowsNoteOnOngoingSession() {
        sessions.status = SessionStatus.ONGOING;

        SessionNote note = service.save(MEMBER, SESSION, "今天状态一般，深蹲减了 10kg", List.of());

        assertEquals("今天状态一般，深蹲减了 10kg", note.note());
        assertNotNull(note.sessionId());
    }

    // ---------------- 假实现 ----------------

    private static class FakeNoteRepository implements SessionNoteRepository {

        SessionNote store;
        private long seq = 1L;

        @Override
        public Optional<SessionNote> findBySessionId(Long sessionId) {
            return Optional.ofNullable(store);
        }

        @Override
        public SessionNote save(SessionNote note) {
            store = new SessionNote(note.id() == null ? seq++ : note.id(), note.sessionId(),
                    note.memberId(), note.note(), note.photoUrls(),
                    note.createdAt() == null ? LocalDateTime.now() : note.createdAt(), LocalDateTime.now());
            return store;
        }

        @Override
        public SessionNote appendPhoto(Long sessionId, Long memberId, String url) {
            List<String> urls = new ArrayList<>(store == null ? List.of() : store.photoUrls());
            urls.add(url);
            return save(new SessionNote(store == null ? null : store.id(), sessionId, memberId,
                    store == null ? null : store.note(), urls, null, null));
        }

        @Override
        public List<SessionNote> listByMember(Long memberId, int limit) {
            return store == null ? List.of() : List.of(store);
        }
    }

    private static class FakeSessionRepository implements SessionRepository {

        boolean exists = true;
        Long owner = MEMBER;
        SessionStatus status = SessionStatus.FINISHED;

        @Override
        public WorkoutSession save(WorkoutSession session) {
            return session;
        }

        @Override
        public Optional<WorkoutSession> findById(Long id) {
            if (!exists) {
                return Optional.empty();
            }
            return Optional.of(new WorkoutSession(id, null, owner, LocalDateTime.now(),
                    LocalDateTime.now(), 1800, status));
        }

    }

    private static class FakePhotoStorage implements PhotoStoragePort {

        String lastExtension;
        private int seq = 0;

        @Override
        public String store(Long sessionId, String extension, byte[] bytes) {
            lastExtension = extension;
            return "/files/session-" + sessionId + "/photo" + (++seq) + "." + extension;
        }
    }
}