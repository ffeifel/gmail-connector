# Separate File Export Feature

This document describes the enhanced export functionality that saves email attachments as individual files with their correct MIME types and extensions.

## Overview

The separate file export feature allows you to:
1. **Save emails as .eml files** (for email client compatibility)
2. **Save attachments as individual files** with proper extensions (PDF, DOCX, JPG, etc.)
3. **Organize files in directories** with clear naming conventions
4. **Preserve original file types** based on MIME type detection

## File Structure

When exporting with separate attachments, the following structure is created:

```
/output/directory/
├── 001_messageId123_Meeting_Notes.eml
├── 001_messageId123_Meeting_Notes_attachments/
│   ├── 01_presentation.pdf
│   ├── 02_budget.xlsx
│   └── 03_photo.jpg
├── 002_messageId456_Invoice.eml
├── 002_messageId456_Invoice_attachments/
│   └── 01_invoice_2024.pdf
└── 003_messageId789_Report.eml
```

## API Endpoints

### 1. Export Multiple Emails with Separate Attachments

```http
GET /email/export?saveAttachmentsSeparately=true&outputDirectory=/path/to/export&query=has:attachment&maxResults=10
```

**Parameters:**
- `saveAttachmentsSeparately=true` - Enable separate file saving
- `outputDirectory` - Directory to save files
- `query` - Gmail search query (optional)
- `maxResults` - Number of emails to export (default: 10)
- `includeAttachments=false` - Keep false when using separate saving

**Response:**
```json
{
  "success": true,
  "exportedFileCount": 15,
  "files": [
    "/path/to/export/001_abc123_Subject.eml",
    "/path/to/export/001_abc123_Subject_attachments/01_document.pdf",
    "/path/to/export/001_abc123_Subject_attachments/02_image.jpg",
    "/path/to/export/002_def456_Another.eml"
  ],
  "query": "has:attachment",
  "includeAttachments": false,
  "saveAttachmentsSeparately": true
}
```

### 2. Export Single Email with Separate Attachments

```http
GET /email/{messageId}/export-separate?outputDirectory=/path/to/export&baseFilename=my_email
```

**Parameters:**
- `outputDirectory` - Directory to save files
- `baseFilename` - Base name for files (optional, defaults to email_{messageId})

**Response:**
```json
{
  "success": true,
  "messageId": "abc123",
  "emlFile": "/path/to/export/my_email.eml",
  "attachmentFiles": [
    "/path/to/export/my_email_attachments/01_document.pdf",
    "/path/to/export/my_email_attachments/02_spreadsheet.xlsx"
  ],
  "attachmentCount": 2
}
```

## File Naming Convention

### Email Files
- Format: `{sequence}_{messageId}_{safeSubject}.eml`
- Example: `001_1f2e3d4c_Meeting_Notes.eml`

### Attachment Directory
- Format: `{baseFilename}_attachments/`
- Example: `001_1f2e3d4c_Meeting_Notes_attachments/`

### Attachment Files
- Format: `{sequence}_{originalFilename}` or `{sequence}_{baseName}.{extension}`
- Examples:
  - `01_presentation.pdf` (original filename preserved)
  - `02_document.docx` (MIME type based extension)
  - `03_attachment.bin` (unknown MIME type)

## Supported File Types

The system recognizes and creates proper extensions for:

### Documents
- **PDF**: `application/pdf` → `.pdf`
- **Word**: `application/msword` → `.doc`
- **Word (Modern)**: `application/vnd.openxmlformats-officedocument.wordprocessingml.document` → `.docx`
- **Excel**: `application/vnd.ms-excel` → `.xls`
- **Excel (Modern)**: `application/vnd.openxmlformats-officedocument.spreadsheetml.sheet` → `.xlsx`
- **PowerPoint**: `application/vnd.ms-powerpoint` → `.ppt`
- **PowerPoint (Modern)**: `application/vnd.openxmlformats-officedocument.presentationml.presentation` → `.pptx`
- **OpenDocument Text**: `application/vnd.oasis.opendocument.text` → `.odt`

### Images
- **JPEG**: `image/jpeg` → `.jpg`
- **PNG**: `image/png` → `.png`
- **GIF**: `image/gif` → `.gif`
- **BMP**: `image/bmp` → `.bmp`
- **SVG**: `image/svg+xml` → `.svg`
- **TIFF**: `image/tiff` → `.tiff`

### Archives
- **ZIP**: `application/zip` → `.zip`
- **RAR**: `application/x-rar-compressed` → `.rar`
- **7-Zip**: `application/x-7z-compressed` → `.7z`
- **TAR**: `application/x-tar` → `.tar`
- **GZIP**: `application/gzip` → `.gz`

### Text Files
- **Plain Text**: `text/plain` → `.txt`
- **HTML**: `text/html` → `.html`
- **CSV**: `text/csv` → `.csv`
- **JSON**: `application/json` → `.json`
- **XML**: `text/xml` → `.xml`

### Media Files
- **MP3**: `audio/mpeg` → `.mp3`
- **WAV**: `audio/wav` → `.wav`
- **MP4**: `video/mp4` → `.mp4`
- **AVI**: `video/x-msvideo` → `.avi`

## Usage Examples

### 1. Export Emails with PDF Attachments Only
```bash
curl "http://localhost:8080/email/export?query=has:attachment filename:pdf&saveAttachmentsSeparately=true&outputDirectory=/tmp/pdfs&maxResults=5"
```

**Result:**
- Each email saved as `.eml`
- PDF attachments saved as individual `.pdf` files
- Organized in separate directories per email

### 2. Export Recent Emails with All Attachments
```bash
curl "http://localhost:8080/email/export?query=newer_than:1d has:attachment&saveAttachmentsSeparately=true&outputDirectory=/tmp/recent&maxResults=20"
```

### 3. Export Single Email
```bash
curl "http://localhost:8080/email/abc123/export-separate?outputDirectory=/tmp/single&baseFilename=important_email"
```

**Result:**
```
/tmp/single/
├── important_email.eml
└── important_email_attachments/
    ├── 01_contract.pdf
    ├── 02_invoice.xlsx
    └── 03_signature.png
```

## File System Safety

### Filename Sanitization
- Special characters replaced with underscores
- Long filenames truncated to reasonable lengths
- Collision-free naming with sequence numbers

### Directory Structure
- Automatic directory creation
- Separate subdirectories for each email's attachments
- Clean separation between emails and attachments

## Java API Usage

### Service Layer
```java
@Inject
GmailService gmailService;

// Export with separate attachments
List<String> files = gmailService.exportEmailsToEmlFiles(
    "has:attachment", 10, "/export/path", false, true);

// Export single email
Map<String, Object> result = gmailService.exportSingleEmailWithSeparateAttachments(
    "messageId", "/export/path", "my_email");
```

### Attachment Processing
```java
// Save attachments from an email
List<String> attachmentPaths = gmailService.saveAttachmentsToFiles(
    emailMessage, outputDirectory, "base_filename");
```

## Benefits

### 1. **File Type Preservation**
- PDFs remain as `.pdf` files
- Images keep their original formats
- Documents maintain compatibility with native applications

### 2. **Email Client Compatibility**
- `.eml` files open in any email client
- Clean email structure without embedded bloat
- Original email formatting preserved

### 3. **Organization**
- Clear directory structure
- Easy to locate specific attachments
- Batch processing support

### 4. **Flexibility**
- Choose between embedded or separate storage
- Configurable file naming
- Support for unknown file types

## Error Handling

- **Missing attachments**: Logged but don't stop export
- **Invalid filenames**: Automatically sanitized
- **Directory issues**: Automatic creation with error recovery
- **MIME type unknown**: Falls back to `.bin` extension
- **Individual failures**: Don't affect other emails in batch

## Performance Considerations

- **Memory efficient**: Attachments streamed to disk
- **Parallel processing**: Each email processed independently
- **Error isolation**: One failure doesn't affect others
- **Progress logging**: Track export progress

This separate file export feature provides the best of both worlds: clean email files for email clients and native file formats for attachments!
