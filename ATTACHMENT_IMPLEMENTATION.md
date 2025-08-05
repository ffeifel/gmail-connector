# Gmail Attachment Implementation

This document describes the implementation of attachment downloading and storage in the Gmail connector.

## Features Implemented

### 1. Enhanced EmailAttachment Model
- Added `data` field (byte[]) to store the actual attachment content
- Added `base64Data` field (String) for JSON serialization
- Automatic conversion between byte[] and base64 formats
- Enhanced toString() method showing data availability and size

### 2. Attachment Parsing and Detection
- **Recursive parsing** of Gmail message structure to find attachments
- **Multiple detection methods**:
  - Gmail attachment ID presence
  - Content-Disposition headers (attachment/inline)
  - Filename parameters in headers
- **Robust filename extraction** from various sources:
  - Direct filename property
  - Content-Disposition headers
  - Content-Type headers
  - RFC 2231 encoded filenames support

### 3. Attachment Download Functionality
- **Dual download approaches**:
  - Embedded data extraction (for small attachments)
  - Gmail API attachment download (for larger attachments)
- **Configurable auto-download** behavior
- **Size-based filtering** to prevent memory issues
- **Public download API** for on-demand downloads

### 4. Configuration Options
- `gmail.attachment.auto-download`: Enable/disable automatic downloading (default: false)
- `gmail.attachment.max-size`: Maximum size for auto-download (default: 10MB)

## Usage Examples

### Basic Usage (Metadata Only)
```java
// By default, only attachment metadata is collected
List<EmailMessage> messages = gmailService.listMessages("has:attachment", 10);
for (EmailMessage message : messages) {
    if (message.getAttachments() != null) {
        for (EmailAttachment attachment : message.getAttachments()) {
            System.out.println("Attachment: " + attachment.getFilename() + 
                             " (" + attachment.getSize() + " bytes)");
            // attachment.getData() will be null unless downloaded
        }
    }
}
```

### Force Download All Attachments
```java
// This method will download all attachments regardless of configuration
List<EmailMessage> messages = gmailService.listMessagesWithAttachments("has:attachment", 10);
for (EmailMessage message : messages) {
    if (message.getAttachments() != null) {
        for (EmailAttachment attachment : message.getAttachments()) {
            System.out.println("Attachment: " + attachment.getFilename() + 
                             " (" + attachment.getSize() + " bytes)");
            // attachment.getData() will contain the actual file content
            if (attachment.getData() != null) {
                System.out.println("Downloaded " + attachment.getData().length + " bytes");
            }
        }
    }
}
```

### Download Individual Attachment
```java
// Download a specific attachment on-demand
byte[] attachmentData = gmailService.downloadAttachment(messageId, attachmentId);
if (attachmentData != null) {
    // Save to file, process, etc.
    Files.write(Paths.get("downloaded_file.pdf"), attachmentData);
}
```

### Enable Auto-Download in Configuration
```yaml
gmail:
  attachment:
    auto-download: true
    max-size: 5242880  # 5MB limit
```

## Configuration Details

### Auto-Download Behavior
- **Disabled by default** for performance reasons
- When enabled, downloads attachments smaller than `max-size`
- Logs size-based filtering decisions
- Falls back to metadata-only on errors

### Memory Considerations
- Large attachments can consume significant memory
- Base64 encoding increases memory usage by ~33%
- Consider implementing streaming for very large files
- Default 10MB limit prevents most memory issues

## Implementation Details

### Key Methods
- `parseAttachments()`: Main parsing logic
- `isAttachment()`: Multi-criteria attachment detection
- `downloadAttachmentData()`: Private download with fallbacks
- `downloadAttachment()`: Public API for on-demand downloads
- `createAttachment()`: Factory method with optional download

### Error Handling
- Graceful fallback to metadata-only on download failures
- Comprehensive logging for debugging
- Default configuration when config is missing
- Non-blocking errors to prevent email parsing failures

### File Format Support
- Automatic MIME type to file extension mapping
- Support for common office formats (PDF, DOC, XLS, etc.)
- Image format detection (JPG, PNG, GIF)
- Archive format support (ZIP)
- Fallback to generic binary for unknown types

## Performance Notes
- Attachment metadata is always collected (minimal overhead)
- Data download only happens when configured or explicitly requested
- Embedded small attachments are extracted efficiently
- Large attachments require separate API calls
- Consider implementing caching for frequently accessed attachments
