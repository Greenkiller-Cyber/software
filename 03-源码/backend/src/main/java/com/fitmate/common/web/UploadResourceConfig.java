package com.fitmate.common.web;

import org.springframework.beans.factory.annotation.Value;
import org.springframework.context.annotation.Configuration;
import org.springframework.web.servlet.config.annotation.ResourceHandlerRegistry;
import org.springframework.web.servlet.config.annotation.WebMvcConfigurer;

import java.nio.file.Path;
import java.nio.file.Paths;

/**
 * 训练照片的静态资源映射（FR-16）。
 *
 * <p>`/files/**` → `fitmate.upload-dir`（默认 `./uploads`）。
 * 照片是公开可读的静态资源（文件名是 UUID，无法枚举），所以**不经过认证拦截器** ——
 * 这也意味着图片 URL 一旦泄露任何人可见；本期接受这个权衡（训练照片不是敏感数据），
 * 若将来要收紧，改成带签名的短期 URL 即可，存储层不用动。
 */
@Configuration
public class UploadResourceConfig implements WebMvcConfigurer {

    private final String uploadDir;

    public UploadResourceConfig(@Value("${fitmate.upload-dir:./uploads}") String uploadDir) {
        this.uploadDir = uploadDir;
    }

    @Override
    public void addResourceHandlers(ResourceHandlerRegistry registry) {
        Path root = Paths.get(uploadDir).toAbsolutePath().normalize();
        // 末尾必须有斜杠：`Path.toUri()` 在目录不存在时不会带斜杠，Spring 会把它当成前缀拼错路径，
        // 表现是上传成功但 GET /files/... 一律 404（本轮就踩了这个坑）。
        String location = root.toUri().toString();
        if (!location.endsWith("/")) {
            location = location + "/";
        }
        registry.addResourceHandler("/files/**").addResourceLocations(location);
    }
}