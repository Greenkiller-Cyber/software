package com.fitmate.execution.domain;

/**
 * 照片存储端口。
 *
 * <p>为什么抽成端口：本期是单机部署，照片落在本地磁盘（`fitmate.upload-dir`）；
 * 哪天换对象存储（OSS/S3），只替换实现，应用层与表结构都不用动 ——
 * 这也是 ADR-006「单机 jar + Nginx」留下的升级路径。
 */
public interface PhotoStoragePort {

    /** 允许的图片扩展名（同时用于 Content-Type 白名单校验）。 */
    String JPEG = "jpg";

    String PNG = "png";

    String WEBP = "webp";

    /** 单张照片上限 5MB：手机直出照片通常 2–4MB，再大就是没压缩的原始文件。 */
    long MAX_BYTES = 5L * 1024 * 1024;

    /**
     * 保存一张照片。
     *
     * @param sessionId 会话 ID，用于分目录（便于按会话清理）
     * @param extension 已校验过的扩展名
     * @param bytes     文件内容
     * @return 可对外访问的相对 URL，例如 `/files/session-11/3f2a.jpg`
     */
    String store(Long sessionId, String extension, byte[] bytes);
}