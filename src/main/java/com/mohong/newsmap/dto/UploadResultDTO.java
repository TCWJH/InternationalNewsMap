package com.mohong.newsmap.dto;

/**
 * 文件上传结果 DTO
 */
public class UploadResultDTO {

    /** 是否成功 */
    private boolean success;

    /** 结果消息 */
    private String message;

    /** 文件访问 URL（相对路径） */
    private String fileUrl;

    /** 文件名 */
    private String fileName;

    /** 文件大小（字节） */
    private long fileSize;

    /** 文件类型（MIME） */
    private String contentType;

    public UploadResultDTO() {}

    public UploadResultDTO(boolean success, String message) {
        this.success = success;
        this.message = message;
    }

    public static UploadResultDTO success(String fileUrl, String fileName, long fileSize, String contentType) {
        UploadResultDTO result = new UploadResultDTO(true, "上传成功");
        result.setFileUrl(fileUrl);
        result.setFileName(fileName);
        result.setFileSize(fileSize);
        result.setContentType(contentType);
        return result;
    }

    public static UploadResultDTO failure(String message) {
        return new UploadResultDTO(false, message);
    }

    // ============ Getter / Setter ============

    public boolean isSuccess() { return success; }
    public void setSuccess(boolean success) { this.success = success; }

    public String getMessage() { return message; }
    public void setMessage(String message) { this.message = message; }

    public String getFileUrl() { return fileUrl; }
    public void setFileUrl(String fileUrl) { this.fileUrl = fileUrl; }

    public String getFileName() { return fileName; }
    public void setFileName(String fileName) { this.fileName = fileName; }

    public long getFileSize() { return fileSize; }
    public void setFileSize(long fileSize) { this.fileSize = fileSize; }

    public String getContentType() { return contentType; }
    public void setContentType(String contentType) { this.contentType = contentType; }
}
