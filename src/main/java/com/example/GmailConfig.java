package com.example;

import io.smallrye.config.ConfigMapping;

import java.util.List;

@ConfigMapping(prefix = "gmail")
public interface GmailConfig {
    String clientId();
    String clientSecret();
    String redirectUri();
    List<String> scopes();
    String applicationName();
    String tokensDirectoryPath();
    
    // Attachment configuration
    AttachmentConfig attachment();
    
    interface AttachmentConfig {
        /**
         * Whether to automatically download attachment data when parsing emails
         * Default: false (for performance reasons)
         */
        boolean autoDownload();
        
        /**
         * Maximum size in bytes for attachments to download automatically
         * Default: 10MB (10485760 bytes)
         */
        long maxSize();
    }
}
