package com.fitmate.execution.controller.dto;

import jakarta.validation.constraints.Size;

import java.util.List;

/**
 * 训练笔记写入请求（FR-16）。
 *
 * <p>照片由前端整体提交：增删都在这个数组里，省掉"删除某一张"的独立接口。
 * 但地址必须是上传接口返回的 `/files/...`，不接受外部链接（见 `SessionNoteService`）。
 */
public record SessionNoteRequest(
        @Size(max = 500, message = "笔记最多 500 字")
        String note,
        @Size(max = 5, message = "最多 5 张照片")
        List<String> photoUrls
) {
}