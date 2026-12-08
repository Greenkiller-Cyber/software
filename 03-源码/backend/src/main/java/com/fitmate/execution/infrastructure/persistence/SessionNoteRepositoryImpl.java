package com.fitmate.execution.infrastructure.persistence;

import com.baomidou.mybatisplus.core.toolkit.Wrappers;
import com.fitmate.execution.domain.SessionNote;
import com.fitmate.execution.domain.SessionNoteRepository;
import org.springframework.stereotype.Repository;

import java.util.ArrayList;
import java.util.List;
import java.util.Optional;

/**
 * 训练笔记仓储实现。
 *
 * <p>`photo_urls` 在库里是 JSON，读出后转成 `List<String>`。解析失败不抛异常而是当空列表：
 * 一张照片地址坏掉不应该让"训练日志"整页打不开 —— 笔记正文仍然有价值。
 */
@Repository
public class SessionNoteRepositoryImpl implements SessionNoteRepository {

    private final SessionNoteMapper mapper;

    public SessionNoteRepositoryImpl(SessionNoteMapper mapper) {
        this.mapper = mapper;
    }

    @Override
    public Optional<SessionNote> findBySessionId(Long sessionId) {
        return Optional.ofNullable(mapper.selectOne(Wrappers.<SessionNoteDO>lambdaQuery()
                        .eq(SessionNoteDO::getSessionId, sessionId)
                        .last("LIMIT 1")))
                .map(this::toDomain);
    }

    @Override
    public SessionNote save(SessionNote note) {
        SessionNoteDO existing = note.id() == null ? null : mapper.selectById(note.id());
        if (existing == null) {
            SessionNoteDO row = new SessionNoteDO();
            row.setSessionId(note.sessionId());
            row.setMemberId(note.memberId());
            row.setNote(note.note());
            row.setPhotoUrls(writeUrls(note.photoUrls()));
            mapper.insert(row);
            return toDomain(mapper.selectById(row.getId()));
        }
        existing.setNote(note.note());
        existing.setPhotoUrls(writeUrls(note.photoUrls()));
        mapper.updateById(existing);
        return toDomain(mapper.selectById(existing.getId()));
    }

    @Override
    public SessionNote appendPhoto(Long sessionId, Long memberId, String url) {
        Optional<SessionNote> existing = findBySessionId(sessionId);
        if (existing.isPresent()) {
            SessionNote note = existing.get();
            List<String> urls = new ArrayList<>(note.photoUrls());
            urls.add(url);
            return save(new SessionNote(note.id(), sessionId, memberId, note.note(), urls,
                    note.createdAt(), note.updatedAt()));
        }
        return save(new SessionNote(null, sessionId, memberId, null, List.of(url), null, null));
    }

    @Override
    public List<SessionNote> listByMember(Long memberId, int limit) {
        return mapper.selectList(Wrappers.<SessionNoteDO>lambdaQuery()
                        .eq(SessionNoteDO::getMemberId, memberId)
                        .orderByDesc(SessionNoteDO::getCreatedAt)
                        .last("LIMIT " + Math.max(1, limit)))
                .stream().map(this::toDomain).toList();
    }

    private SessionNote toDomain(SessionNoteDO row) {
        return new SessionNote(row.getId(), row.getSessionId(), row.getMemberId(),
                row.getNote(), parseUrls(row.getPhotoUrls()), row.getCreatedAt(), row.getUpdatedAt());
    }

    private String writeUrls(List<String> urls) {
        if (urls == null || urls.isEmpty()) {
            return "[]";
        }
        return urls.stream()
                .map(u -> "\"" + u.replace("\\", "\\\\").replace("\"", "\\\"") + "\"")
                .reduce((a, b) -> a + "," + b)
                .map(joined -> "[" + joined + "]")
                .orElse("[]");
    }

    private List<String> parseUrls(String json) {
        if (json == null || json.isBlank()) {
            return List.of();
        }
        String body = json.trim();
        if (body.startsWith("[")) {
            body = body.substring(1);
        }
        if (body.endsWith("]")) {
            body = body.substring(0, body.length() - 1);
        }
        if (body.isBlank()) {
            return List.of();
        }
        List<String> urls = new ArrayList<>();
        for (String part : body.split(",")) {
            String value = part.trim();
            if (value.startsWith("\"") && value.endsWith("\"") && value.length() >= 2) {
                value = value.substring(1, value.length() - 1)
                        .replace("\\\"", "\"")
                        .replace("\\\\", "\\");
            }
            if (!value.isBlank()) {
                urls.add(value);
            }
        }
        return urls;
    }
}