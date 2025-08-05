# EML Export Implementation

This document describes the implementation of email export to .eml format in the Gmail connector.

## Overview

The EML export functionality allows you to save Gmail messages (with or without attachments) as standard `.eml` files that can be opened by most email clients like Outlook, Thunderbird, Apple Mail, etc.

## Features

### 1. Two Export Methods

#### **Raw Export** (Recommended for accuracy)
- Uses the original raw email data from Gmail
- Preserves all original headers, formatting, and structure
- Best for emails without special attachment processing needs
- Fastest and most accurate method

#### **Reconstructed Export** (For attachment processing)
- Rebuilds the email from parsed components
- Allows for attachment data modification/filtering
- Useful when you need to process attachments
- Slightly slower but more flexible

### 2. Attachment Handling
- **Automatic Download**: Downloads all attachments when `includeAttachments=true`
- **Selective Download**: Only downloads attachments that aren't already cached
- **MIME Type Detection**: Properly sets MIME types for attachments
- **Filename Preservation**: Maintains original filenames with proper encoding
- **Size Limits**: Respects configuration limits for large attachments

### 3. Multiple Export Modes
- **Single Email Export**: Export one specific email
- **Batch Export**: Export multiple emails based on search criteria
- **Directory Organization**: Automatically creates safe filenames and directory structure

## REST API Endpoints

### Export Single Email
```http
GET /email/{messageId}/export?outputPath=/path/to/file.eml&includeAttachments=true
```

**Parameters:**
- `messageId` (path): Gmail message ID
- `outputPath` (query): Full path where to save the .eml file
- `includeAttachments` (query, optional): Include attachments (default: false)

**Response:**
```json
{
  "success": true,
  "filePath": "/absolute/path/to/file.eml",
  "includeAttachments": true
}
```

### Export Multiple Emails
```http
GET /email/export?query=has:attachment&maxResults=10&outputDirectory=/path/to/directory&includeAttachments=true
```

**Parameters:**
- `query` (query, optional): Gmail search query (default: empty = all emails)
- `maxResults` (query, optional): Maximum number of emails (default: 10)
- `outputDirectory` (query): Directory where to save .eml files
- `includeAttachments` (query, optional): Include attachments (default: false)

**Response:**
```json
{
  "success": true,
  "exportedCount": 5,
  "files": [
    "/path/to/directory/001_messageId1_Subject_1.eml",
    "/path/to/directory/002_messageId2_Subject_2.eml"
  ],
  "query": "has:attachment",
  "includeAttachments": true
}
```

## Usage Examples

### 1. Export Single Email (Raw Format)
```bash
curl "http://localhost:8080/email/abc123/export?outputPath=/tmp/email.eml"
```

### 2. Export Single Email with Attachments
```bash
curl "http://localhost:8080/email/abc123/export?outputPath=/tmp/email_with_attachments.eml&includeAttachments=true"
```

### 3. Export All Emails with Attachments
```bash
curl "http://localhost:8080/email/export?query=has:attachment&maxResults=50&outputDirectory=/tmp/gmail_export&includeAttachments=true"
```

### 4. Export Recent Emails
```bash
curl "http://localhost:8080/email/export?query=newer_than:1d&maxResults=20&outputDirectory=/tmp/recent_emails"
```

### 5. Export Emails from Specific Sender
```bash
curl "http://localhost:8080/email/export?query=from:example@domain.com&outputDirectory=/tmp/sender_emails"
```

## Java API Usage

### Direct Service Usage
```java
@Inject
GmailService gmailService;

// Export single email (raw format)
String filePath = gmailService.writeEmailToEmlFile("messageId", "/path/to/file.eml");

// Export single email with attachments (reconstructed)
EmailMessage email = gmailService.getMessage("messageId");
String filePath = gmailService.writeEmailWithAttachmentsToEmlFile(email, "/path/to/file.eml");

// Export multiple emails
List<String> files = gmailService.exportEmailsToEmlFiles(
    "has:attachment", 10, "/export/directory", true);
```

## File Naming Convention

When exporting multiple emails, files are automatically named using this pattern:
```
{sequence}_{messageId}_{safeSubject}.eml
```

Examples:
- `001_abc123def_Meeting_Notes.eml`
- `002_xyz456uvw_Invoice_Payment_Due.eml`
- `003_mno789pqr_No_Subject.eml`

**Safety Features:**
- Special characters are replaced with underscores
- Subject is truncated to 50 characters
- Sequence numbers ensure unique filenames
- Invalid filename characters are sanitized

## Technical Implementation

### Core Methods

#### `writeEmailToEmlFile(messageId, outputPath)`
- Fetches raw email data from Gmail API
- Directly writes Base64-decoded content to file
- Preserves original email structure perfectly
- Best performance and accuracy

#### `writeEmailWithAttachmentsToEmlFile(emailMessage, outputPath)`
- Reconstructs email from parsed EmailMessage object
- Downloads and embeds attachment data
- Creates proper MIME multipart structure
- Handles attachment encoding and disposition

#### `exportEmailsToEmlFiles(query, maxResults, outputDirectory, includeAttachments)`
- Batch processes multiple emails
- Creates output directory structure
- Handles individual export failures gracefully
- Returns list of successfully created files

### MIME Message Construction

For reconstructed emails with attachments:

1. **Headers**: From, To, Subject, Date are set from parsed data
2. **Body Detection**: Automatically detects HTML vs plain text content
3. **Multipart Structure**: 
   - Text/HTML body part
   - Attachment parts with proper disposition
4. **Attachment Encoding**: Binary data is properly encoded for MIME
5. **Content-Disposition**: Sets appropriate attachment headers

## Configuration

### Attachment Auto-Download
```yaml
gmail:
  attachment:
    auto-download: false    # Enable automatic download during parsing
    max-size: 10485760     # 10MB limit for auto-download
```

### Performance Considerations

- **Memory Usage**: Large attachments consume significant memory
- **Download Time**: Attachments require additional API calls
- **Bandwidth**: Each attachment download uses bandwidth
- **Rate Limits**: Gmail API has rate limits for attachment downloads

## Error Handling

- **File System Errors**: Directory creation, permission issues
- **Gmail API Errors**: Authentication, rate limits, network issues
- **Attachment Errors**: Missing attachments don't fail entire export
- **Encoding Errors**: Handles various filename encodings gracefully

## Supported Email Clients

The generated .eml files are compatible with:
- ✅ Microsoft Outlook (all versions)
- ✅ Mozilla Thunderbird
- ✅ Apple Mail
- ✅ Gmail (import via Google Takeout)
- ✅ Most desktop email clients
- ✅ Email forensics tools

## Limitations

1. **Large Attachments**: Memory constraints for very large files
2. **Complex Formatting**: Some advanced Gmail formatting may not preserve perfectly in reconstructed mode
3. **Embedded Images**: Inline images may not display correctly in some clients
4. **Rate Limits**: Gmail API limits may affect batch exports

## Best Practices

1. **Use Raw Format**: For maximum fidelity when attachments aren't needed
2. **Batch Processing**: Export multiple emails efficiently with single API calls
3. **Directory Organization**: Use descriptive output directories
4. **Error Handling**: Always check response status for individual exports
5. **Testing**: Verify .eml files open correctly in target email clients
