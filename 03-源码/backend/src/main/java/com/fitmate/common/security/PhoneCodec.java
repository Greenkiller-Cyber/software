package com.fitmate.common.security;

import org.springframework.beans.factory.annotation.Value;
import org.springframework.stereotype.Component;

import javax.crypto.Cipher;
import javax.crypto.spec.GCMParameterSpec;
import javax.crypto.spec.SecretKeySpec;
import java.nio.charset.StandardCharsets;
import java.security.MessageDigest;
import java.security.SecureRandom;
import java.util.Base64;

/**
 * 手机号处理：**哈希用于查询，密文用于存储**（§4.8）。
 *
 * <p>为什么必须拆成两份：
 * AES-GCM 用随机 IV，同一手机号每次加密结果不同，无法建唯一索引；
 * 而手机号必须唯一。于是引入固定盐的 SHA-256 作为查询键（phone_hash），
 * 密文（phone_cipher）只用于将来需要回显时解密。
 *
 * <p>哈希用固定盐而非随机盐：随机盐会让"按手机号查用户"退化为全表扫描。
 * 代价是同一个手机号在不同环境哈希值相同 —— 因此盐按环境区分（部署时覆盖 PHONE_SALT）。
 */
@Component
public class PhoneCodec {

    private static final int GCM_IV_BYTES = 12;
    private static final int GCM_TAG_BITS = 128;

    private final String salt;
    private final SecretKeySpec aesKey;
    private final SecureRandom random = new SecureRandom();

    public PhoneCodec(@Value("${fitmate.security.phone-salt:fitmate-demo}") String salt,
                      @Value("${fitmate.security.phone-key:dev-only-phone-key-change-me}") String keyMaterial) {
        this.salt = salt;
        this.aesKey = new SecretKeySpec(sha256Bytes(keyMaterial), "AES");
    }

    /**
     * 查询用哈希：hex(SHA-256(salt + ":" + phone))。
     */
    public String hash(String phone) {
        byte[] digest = sha256Bytes(salt + ":" + phone);
        StringBuilder sb = new StringBuilder(digest.length * 2);
        for (byte b : digest) {
            sb.append(String.format("%02x", b));
        }
        return sb.toString();
    }

    /**
     * 存储用密文：Base64(IV ‖ ciphertext+tag)。解密只在必要时使用，本版本不展示明文手机号。
     */
    public String encrypt(String phone) {
        try {
            byte[] iv = new byte[GCM_IV_BYTES];
            random.nextBytes(iv);
            Cipher cipher = Cipher.getInstance("AES/GCM/NoPadding");
            cipher.init(Cipher.ENCRYPT_MODE, aesKey, new GCMParameterSpec(GCM_TAG_BITS, iv));
            byte[] encrypted = cipher.doFinal(phone.getBytes(StandardCharsets.UTF_8));

            byte[] out = new byte[iv.length + encrypted.length];
            System.arraycopy(iv, 0, out, 0, iv.length);
            System.arraycopy(encrypted, 0, out, iv.length, encrypted.length);
            return Base64.getEncoder().encodeToString(out);
        } catch (Exception e) {
            // 加密失败属于环境/密钥配置问题，不能静默降级为明文存储
            throw new IllegalStateException("手机号加密失败", e);
        }
    }

    private byte[] sha256Bytes(String input) {
        try {
            return MessageDigest.getInstance("SHA-256").digest(input.getBytes(StandardCharsets.UTF_8));
        } catch (Exception e) {
            throw new IllegalStateException("SHA-256 不可用", e);
        }
    }
}