package com.fitmate.execution.infrastructure.storage;

import com.fitmate.common.BizException;
import com.fitmate.common.ErrorCode;
import com.fitmate.execution.domain.PhotoStoragePort;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.stereotype.Component;

import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.nio.file.Paths;
import java.util.UUID;

/**
 * 本地磁盘照片存储。
 *
 * <p>路径规则：`{uploadDir}/session-{id}/{uuid}.{ext}`，对外以 `/files/session-{id}/...` 提供。
 * 三个细节：
 * <ul>
 *   <li>文件名用 UUID，**不用上传时的原始文件名** —— 原始名可能带路径分隔符或中文，
 *       既是路径穿越的风险点，也会让 Nginx/浏览器处理起来更麻烦；</li>
 *   <li>目录按会话分，删除某个会话的照片时整目录可用；</li>
 *   <li>写入失败包成 INTERNAL 而不是抛 IOException：控制器不该看到 IO 异常类型。</li>
 * </ul>
 */
@Component
public class LocalPhotoStorage implements PhotoStoragePort {

    private static final Logger log = LoggerFactory.getLogger(LocalPhotoStorage.class);

    private final Path root;

    public LocalPhotoStorage(@Value("${fitmate.upload-dir:./uploads}") String uploadDir) {
        this.root = Paths.get(uploadDir).toAbsolutePath().normalize();
        log.info("训练照片存储目录：{}", root);
    }

    @Override
    public String store(Long sessionId, String extension, byte[] bytes) {
        String dir = "session-" + sessionId;
        String filename = UUID.randomUUID().toString().replace("-", "") + "." + extension;
        try {
            Path target = root.resolve(dir).resolve(filename).normalize();
            // 防御性检查：resolve 之后必须仍在根目录下（UUID 文件名理论上不可能穿越，但别靠"理论上"）
            if (!target.startsWith(root)) {
                throw new BizException(ErrorCode.INTERNAL, "非法的存储路径");
            }
            Files.createDirectories(target.getParent());
            Files.write(target, bytes);
            return "/files/" + dir + "/" + filename;
        } catch (IOException e) {
            log.error("照片写入失败 session={} ext={}", sessionId, extension, e);
            throw new BizException(ErrorCode.INTERNAL, "照片保存失败，请重试");
        }
    }
}