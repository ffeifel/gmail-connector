package com.example.model;

import com.fasterxml.jackson.annotation.JsonProperty;

public class EmailAttachment {
    
    @JsonProperty("attachmentId")
    private String attachmentId;
    
    @JsonProperty("filename")
    private String filename;
    
    @JsonProperty("mimeType")
    private String mimeType;
    
    @JsonProperty("size")
    private Long size;
    
    @JsonProperty("messageId")
    private String messageId;
    
    @JsonProperty("downloadUrl")
    private String downloadUrl;
    
    @JsonProperty("data")
    private byte[] data;
    
    @JsonProperty("base64Data")
    private String base64Data;
    
    // Constructors
    public EmailAttachment() {
    }
    
    public EmailAttachment(String attachmentId, String filename, String mimeType, Long size, String messageId) {
        this.attachmentId = attachmentId;
        this.filename = filename;
        this.mimeType = mimeType;
        this.size = size;
        this.messageId = messageId;
        this.downloadUrl = "/email/" + messageId + "/attachment/" + attachmentId;
    }
    
    // Getters and Setters
    public String getAttachmentId() {
        return attachmentId;
    }
    
    public void setAttachmentId(String attachmentId) {
        this.attachmentId = attachmentId;
        // Update download URL when attachment ID changes
        if (this.messageId != null) {
            this.downloadUrl = "/email/" + this.messageId + "/attachment/" + attachmentId;
        }
    }
    
    public String getFilename() {
        return filename;
    }
    
    public void setFilename(String filename) {
        this.filename = filename;
    }
    
    public String getMimeType() {
        return mimeType;
    }
    
    public void setMimeType(String mimeType) {
        this.mimeType = mimeType;
    }
    
    public Long getSize() {
        return size;
    }
    
    public void setSize(Long size) {
        this.size = size;
    }
    
    public String getMessageId() {
        return messageId;
    }
    
    public void setMessageId(String messageId) {
        this.messageId = messageId;
        // Update download URL when message ID changes
        if (this.attachmentId != null) {
            this.downloadUrl = "/email/" + messageId + "/attachment/" + this.attachmentId;
        }
    }
    
    public String getDownloadUrl() {
        return downloadUrl;
    }
    
    public void setDownloadUrl(String downloadUrl) {
        this.downloadUrl = downloadUrl;
    }
    
    public byte[] getData() {
        return data;
    }
    
    public void setData(byte[] data) {
        this.data = data;
        // Update base64Data when data changes
        if (data != null) {
            this.base64Data = java.util.Base64.getEncoder().encodeToString(data);
        } else {
            this.base64Data = null;
        }
    }
    
    public String getBase64Data() {
        return base64Data;
    }
    
    public void setBase64Data(String base64Data) {
        this.base64Data = base64Data;
        // Update data when base64Data changes
        if (base64Data != null) {
            this.data = java.util.Base64.getDecoder().decode(base64Data);
        } else {
            this.data = null;
        }
    }
    
    @Override
    public String toString() {
        return "EmailAttachment{" +
                "attachmentId='" + attachmentId + '\'' +
                ", filename='" + filename + '\'' +
                ", mimeType='" + mimeType + '\'' +
                ", size=" + size +
                ", messageId='" + messageId + '\'' +
                ", downloadUrl='" + downloadUrl + '\'' +
                ", hasData=" + (data != null) +
                ", dataSize=" + (data != null ? data.length : 0) +
                '}';
    }
}
