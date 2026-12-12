package com.fitmate.common;

import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.http.converter.HttpMessageNotReadableException;
import org.springframework.web.bind.MethodArgumentNotValidException;
import org.springframework.web.bind.MissingRequestHeaderException;
import org.springframework.web.bind.MissingServletRequestParameterException;
import org.springframework.web.multipart.MaxUploadSizeExceededException;
import org.springframework.web.multipart.MultipartException;
import org.springframework.web.multipart.support.MissingServletRequestPartException;
import org.springframework.web.bind.annotation.ExceptionHandler;
import org.springframework.web.bind.annotation.RestControllerAdvice;
import org.springframework.web.method.annotation.MethodArgumentTypeMismatchException;
import org.springframework.web.servlet.resource.NoResourceFoundException;

/**
 * 全局异常处理：把异常统一转换为 {@code Result}，并映射到合适的 HTTP 状态。
 *
 * <p>注意：安全相关的越权一律走 {@link ErrorCode#FORBIDDEN}，
 * 且响应体不区分「资源不存在」与「无权限」，避免通过错误差异探测他人 ID。
 */
@RestControllerAdvice
public class GlobalExceptionHandler {

    private static final Logger log = LoggerFactory.getLogger(GlobalExceptionHandler.class);

    @ExceptionHandler(BizException.class)
    public ResponseEntity<Result<Void>> handleBiz(BizException ex) {
        ErrorCode code = ex.getErrorCode();
        log.warn("业务异常 code={} message={}", code.getCode(), ex.getMessage());
        return ResponseEntity.status(toHttpStatus(code)).body(Result.fail(code, ex.getMessage()));
    }

    @ExceptionHandler(MethodArgumentNotValidException.class)
    public ResponseEntity<Result<Void>> handleValidation(MethodArgumentNotValidException ex) {
        String detail = ex.getBindingResult().getFieldErrors().stream()
                .map(e -> e.getField() + ": " + e.getDefaultMessage())
                .findFirst()
                .orElse(ErrorCode.PARAM_INVALID.getMessage());
        return ResponseEntity.badRequest().body(Result.fail(ErrorCode.PARAM_INVALID, detail));
    }

    /**
     * 请求体无法解析（JSON 语法错误、字段类型不符）。这是客户端问题，必须是 400 而不是 500，
     * 否则前端会把"我传错了"当成"服务端挂了"去重试。
     */
    @ExceptionHandler(HttpMessageNotReadableException.class)
    public ResponseEntity<Result<Void>> handleUnreadable(HttpMessageNotReadableException ex) {
        log.warn("请求体无法解析：{}", ex.getMessage());
        return ResponseEntity.badRequest()
                .body(Result.fail(ErrorCode.PARAM_INVALID, "请求体格式错误"));
    }

    /**
     * 缺少必需的请求头/查询参数。当前身份来自 X-User-Id（JWT 接入前），
     * 缺它只能是 400 —— 提示调用方补参数，而不是含糊的 500。
     */
    @ExceptionHandler({MissingRequestHeaderException.class, MissingServletRequestParameterException.class})
    public ResponseEntity<Result<Void>> handleMissingParam(Exception ex) {
        String name = ex instanceof MissingRequestHeaderException h ? h.getHeaderName()
                : ((MissingServletRequestParameterException) ex).getParameterName();
        return ResponseEntity.badRequest()
                .body(Result.fail(ErrorCode.PARAM_INVALID, "缺少必需参数：" + name));
    }

    @ExceptionHandler(MethodArgumentTypeMismatchException.class)
    public ResponseEntity<Result<Void>> handleTypeMismatch(MethodArgumentTypeMismatchException ex) {
        return ResponseEntity.badRequest()
                .body(Result.fail(ErrorCode.PARAM_INVALID, "参数 " + ex.getName() + " 取值非法"));
    }

    /**
     * 访问了不存在的路径（例如拼错的 `/api/v1/notifications//read`）。
     * Spring 6.1 起静态资源缺失抛 NoResourceFoundException，不单独处理会被兜底成 500 ——
     * 明明是调用方拼错了地址，却让服务端背锅，还会污染错误率指标。
     */
    @ExceptionHandler(NoResourceFoundException.class)
    public ResponseEntity<Result<Void>> handleNoResource(NoResourceFoundException ex) {
        log.warn("路径不存在：{}", ex.getResourcePath());
        return ResponseEntity.status(HttpStatus.NOT_FOUND)
                .body(Result.fail(ErrorCode.NOT_FOUND, "接口不存在：" + ex.getResourcePath()));
    }

    /**
     * 上传相关错误一律 400：少了 file 部分、文件超过容器上限、multipart 格式坏了。
     *
     * <p>这几种情况默认都会落到兜底的 500 —— 但它们是**客户端**的问题（前端传错字段、用户选了超大文件），
     * 报 500 会让排查方向直接跑偏。本轮就遇到：multipart 拼错时返回 500「服务器内部错误」。
     */
    @ExceptionHandler({MissingServletRequestPartException.class,
            MaxUploadSizeExceededException.class,
            MultipartException.class})
    public ResponseEntity<Result<Void>> handleMultipart(Exception ex) {
        log.warn("上传请求有误：{}", ex.getMessage());
        String message = ex instanceof MissingServletRequestPartException part
                ? "缺少文件字段：" + part.getRequestPartName()
                : ex instanceof MaxUploadSizeExceededException
                ? "文件超过单次上传上限（10MB）"
                : "上传请求格式有误";
        return ResponseEntity.badRequest().body(Result.fail(ErrorCode.PARAM_INVALID, message));
    }

    @ExceptionHandler(Exception.class)
    public ResponseEntity<Result<Void>> handleUnexpected(Exception ex) {
        log.error("未预期异常", ex);
        return ResponseEntity.status(HttpStatus.INTERNAL_SERVER_ERROR)
                .body(Result.fail(ErrorCode.INTERNAL));
    }

    private HttpStatus toHttpStatus(ErrorCode code) {
        return switch (code) {
            case PARAM_INVALID -> HttpStatus.BAD_REQUEST;
            case UNAUTHORIZED -> HttpStatus.UNAUTHORIZED;
            case FORBIDDEN -> HttpStatus.FORBIDDEN;
            case NOT_FOUND -> HttpStatus.NOT_FOUND;
            case CONFLICT -> HttpStatus.CONFLICT;
            case TOO_MANY_REQUESTS -> HttpStatus.TOO_MANY_REQUESTS;
            default -> HttpStatus.INTERNAL_SERVER_ERROR;
        };
    }
}