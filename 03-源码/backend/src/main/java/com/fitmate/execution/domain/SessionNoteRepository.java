package com.fitmate.execution.domain;

import java.util.List;
import java.util.Optional;

/**
 * 训练笔记仓储端口。
 */
public interface SessionNoteRepository {

    Optional<SessionNote> findBySessionId(Long sessionId);

    /** 1:1 upsert：已存在则覆盖，不存在则插入。 */
    SessionNote save(SessionNote note);

    /** 追加一张照片 URL（照片是逐张上传的，不必每次回传整个笔记）。 */
    SessionNote appendPhoto(Long sessionId, Long memberId, String url);

    List<SessionNote> listByMember(Long memberId, int limit);
}