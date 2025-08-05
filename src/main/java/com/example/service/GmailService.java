package com.example.service;

import com.example.GmailConfig;
import com.google.api.client.auth.oauth2.Credential;
import com.google.api.client.extensions.java6.auth.oauth2.AuthorizationCodeInstalledApp;
import com.google.api.client.extensions.jetty.auth.oauth2.LocalServerReceiver;
import com.google.api.client.googleapis.auth.oauth2.GoogleAuthorizationCodeFlow;
import com.google.api.client.googleapis.auth.oauth2.GoogleClientSecrets;
import com.google.api.client.googleapis.javanet.GoogleNetHttpTransport;
import com.google.api.client.http.javanet.NetHttpTransport;
import com.google.api.client.json.JsonFactory;
import com.google.api.client.json.gson.GsonFactory;
import com.google.api.client.util.store.FileDataStoreFactory;
import com.google.api.services.gmail.Gmail;
import com.google.api.services.gmail.model.*;
import jakarta.enterprise.context.ApplicationScoped;
import jakarta.inject.Inject;
import org.jboss.logging.Logger;

import java.io.ByteArrayOutputStream;
import java.io.IOException;
import java.nio.file.Path;
import java.security.GeneralSecurityException;
import java.util.ArrayList;
import java.util.Base64;
import java.util.List;
import java.util.Properties;

import jakarta.mail.MessagingException;
import jakarta.mail.Session;
import jakarta.mail.internet.InternetAddress;
import jakarta.mail.internet.MimeMessage;
import jakarta.mail.internet.MimeBodyPart;
import jakarta.mail.internet.MimeMultipart;

@ApplicationScoped
public class GmailService {

    private static final Logger LOG = Logger.getLogger(GmailService.class);
    private static final JsonFactory JSON_FACTORY = GsonFactory.getDefaultInstance();

    @Inject
    GmailConfig config;

    private Gmail gmailService;

    /**
     * Creates an authorized Credential object.
     */
    private Credential getCredentials(final NetHttpTransport HTTP_TRANSPORT) throws IOException {
        // Create client secrets
        GoogleClientSecrets.Details details = new GoogleClientSecrets.Details();
        details.setClientId(config.clientId());
        details.setClientSecret(config.clientSecret());
        
        GoogleClientSecrets clientSecrets = new GoogleClientSecrets();
        clientSecrets.setInstalled(details);

        // Build flow and trigger user authorization request.
        GoogleAuthorizationCodeFlow flow = new GoogleAuthorizationCodeFlow.Builder(
                HTTP_TRANSPORT, JSON_FACTORY, clientSecrets, config.scopes())
                .setDataStoreFactory(new FileDataStoreFactory(Path.of("client_secret.json").toFile()))
                .setAccessType("offline")
                .setApprovalPrompt("force")
                .build();
        
        LocalServerReceiver receiver = new LocalServerReceiver.Builder().setPort(-1).build();
        return new AuthorizationCodeInstalledApp(flow, receiver).authorize("user");
    }

    /**
     * Initialize Gmail service
     */
    private Gmail getGmailService() throws IOException, GeneralSecurityException {
        if (gmailService == null) {
            final NetHttpTransport HTTP_TRANSPORT = GoogleNetHttpTransport.newTrustedTransport();
            gmailService = new Gmail.Builder(HTTP_TRANSPORT, JSON_FACTORY, getCredentials(HTTP_TRANSPORT))
                    .setApplicationName(config.applicationName())
                    .build();
        }
        return gmailService;
    }

    /**
     * List messages from Gmail inbox
     */
    public List<com.example.model.EmailMessage> listMessages(String query, int maxResults) {
        try {
            Gmail service = getGmailService();
            String user = "me";
            
            ListMessagesResponse response = service.users().messages().list(user)
                    .setQ(query)
                    .setMaxResults((long) maxResults)
                    .execute();

            List<com.google.api.services.gmail.model.Message> messages = response.getMessages();
            List<com.example.model.EmailMessage> emailMessages = new ArrayList<>();

            if (messages != null) {
                for (com.google.api.services.gmail.model.Message message : messages) {
                    com.google.api.services.gmail.model.Message fullMessage = service.users().messages().get(user, message.getId()).execute();
                    emailMessages.add(convertToEmailMessage(fullMessage));
                }
            }

            return emailMessages;
        } catch (Exception e) {
            LOG.error("Error listing messages", e);
            throw new RuntimeException("Failed to list messages", e);
        }
    }

    /**
     * List messages from Gmail inbox with attachment downloading enabled
     */
    public List<com.example.model.EmailMessage> listMessagesWithAttachments(String query, int maxResults) {
        try {
            Gmail service = getGmailService();
            String user = "me";
            
            ListMessagesResponse response = service.users().messages().list(user)
                    .setQ(query)
                    .setMaxResults((long) maxResults)
                    .execute();

            List<com.google.api.services.gmail.model.Message> messages = response.getMessages();
            List<com.example.model.EmailMessage> emailMessages = new ArrayList<>();

            if (messages != null) {
                for (com.google.api.services.gmail.model.Message message : messages) {
                    com.google.api.services.gmail.model.Message fullMessage = service.users().messages().get(user, message.getId()).execute();
                    com.example.model.EmailMessage emailMessage = convertToEmailMessage(fullMessage);
                    
                    // Force download attachments that weren't automatically downloaded
                    if (emailMessage.getAttachments() != null) {
                        for (com.example.model.EmailAttachment attachment : emailMessage.getAttachments()) {
                            if (attachment.getData() == null && attachment.getAttachmentId() != null) {
                                LOG.info("Force downloading attachment: " + attachment.getFilename());
                                byte[] data = downloadAttachment(emailMessage.getId(), attachment.getAttachmentId());
                                if (data != null) {
                                    attachment.setData(data);
                                }
                            }
                        }
                    }
                    
                    emailMessages.add(emailMessage);
                }
            }

            return emailMessages;
        } catch (Exception e) {
            LOG.error("Error listing messages with attachments", e);
            throw new RuntimeException("Failed to list messages with attachments", e);
        }
    }

    /**
     * Send an email
     */
    public String sendEmail(String to, String subject, String body) throws MessagingException, IOException, GeneralSecurityException {
        Gmail service = getGmailService();
        
        Properties props = new Properties();
        props.put("mail.mime.allowutf8", "true");
        Session session = Session.getInstance(props, null);

        MimeMessage email = new MimeMessage(session);
        email.setFrom(new InternetAddress("me"));
        email.addRecipient(jakarta.mail.Message.RecipientType.TO, new InternetAddress(to));
        email.setSubject(subject);
        email.setText(body);

        ByteArrayOutputStream buffer = new ByteArrayOutputStream();
        email.writeTo(buffer);
        byte[] bytes = buffer.toByteArray();
        String encodedEmail = Base64.getUrlEncoder().encodeToString(bytes);
        
        com.google.api.services.gmail.model.Message message = new com.google.api.services.gmail.model.Message();
        message.setRaw(encodedEmail);

        message = service.users().messages().send("me", message).execute();
        LOG.info("Message sent. Message ID: " + message.getId());
        
        return message.getId();
    }

    /**
     * Get a specific message by ID
     */
    public com.example.model.EmailMessage getMessage(String messageId) {
        try {
            Gmail service = getGmailService();
            com.google.api.services.gmail.model.Message message = service.users().messages().get("me", messageId).execute();
            return convertToEmailMessage(message);
        } catch (Exception e) {
            LOG.error("Error getting message", e);
            throw new RuntimeException("Failed to get message", e);
        }
    }

    /**
     * Convert Gmail Message to our EmailMessage model
     */
    private com.example.model.EmailMessage convertToEmailMessage(com.google.api.services.gmail.model.Message message) {
        com.example.model.EmailMessage emailMessage = new com.example.model.EmailMessage();
        emailMessage.setId(message.getId());
        emailMessage.setThreadId(message.getThreadId());
        
        MessagePart payload = message.getPayload();
        if (payload != null && payload.getHeaders() != null) {
            for (MessagePartHeader header : payload.getHeaders()) {
                switch (header.getName().toLowerCase()) {
                    case "from":
                        emailMessage.setFrom(header.getValue());
                        break;
                    case "to":
                        emailMessage.setTo(header.getValue());
                        break;
                    case "subject":
                        emailMessage.setSubject(header.getValue());
                        break;
                    case "date":
                        emailMessage.setDate(header.getValue());
                        break;
                }
            }
            
            // Extract body text and attachments
            String body = extractBodyText(payload);
            emailMessage.setBody(body);
            
            // Parse attachments
            List<com.example.model.EmailAttachment> attachments = parseAttachments(message.getId(), payload);
            emailMessage.setAttachments(attachments);
        }
        
        return emailMessage;
    }

    /**
     * Extract body text from message payload
     */
    private String extractBodyText(MessagePart part) {
        if (part.getBody() != null && part.getBody().getData() != null) {
            byte[] data = Base64.getUrlDecoder().decode(part.getBody().getData());
            return new String(data);
        }
        
        if (part.getParts() != null) {
            for (MessagePart subPart : part.getParts()) {
                if ("text/plain".equals(subPart.getMimeType())) {
                    return extractBodyText(subPart);
                }
            }
            // If no plain text, try HTML
            for (MessagePart subPart : part.getParts()) {
                if ("text/html".equals(subPart.getMimeType())) {
                    return extractBodyText(subPart);
                }
            }
        }
        
        return "";
    }

    /**
     * Parse attachments from message payload
     */
    private List<com.example.model.EmailAttachment> parseAttachments(String messageId, MessagePart part) {
        List<com.example.model.EmailAttachment> attachments = new ArrayList<>();
        
        if (part != null) {
            // Check if this part is an attachment
            if (isAttachment(part)) {
                com.example.model.EmailAttachment attachment = createAttachment(messageId, part);
                if (attachment != null) {
                    attachments.add(attachment);
                }
            }
            
            // Recursively check sub-parts
            if (part.getParts() != null) {
                for (MessagePart subPart : part.getParts()) {
                    attachments.addAll(parseAttachments(messageId, subPart));
                }
            }
        }
        
        return attachments;
    }

    /**
     * Check if a message part is an attachment
     */
    private boolean isAttachment(MessagePart part) {
        if (part.getBody() != null && part.getBody().getAttachmentId() != null) {
            return true;
        }
        
        // Check Content-Disposition header
        if (part.getHeaders() != null) {
            for (MessagePartHeader header : part.getHeaders()) {
                if ("content-disposition".equalsIgnoreCase(header.getName())) {
                    String disposition = header.getValue().toLowerCase();
                    if (disposition.startsWith("attachment") || disposition.startsWith("inline")) {
                        return true;
                    }
                }
            }
        }
        
        // Check if it has a filename parameter
        return getFilename(part) != null;
    }

    /**
     * Extract filename from message part
     */
    private String getFilename(MessagePart part) {
        if (part.getFilename() != null && !part.getFilename().isEmpty()) {
            return part.getFilename();
        }
        
        // Check headers for filename
        if (part.getHeaders() != null) {
            for (MessagePartHeader header : part.getHeaders()) {
                String headerName = header.getName().toLowerCase();
                String headerValue = header.getValue();
                
                if ("content-disposition".equals(headerName)) {
                    // Parse filename from Content-Disposition header
                    String filename = parseFilenameFromHeader(headerValue);
                    if (filename != null) {
                        return filename;
                    }
                } else if ("content-type".equals(headerName)) {
                    // Parse filename from Content-Type header
                    String filename = parseFilenameFromHeader(headerValue);
                    if (filename != null) {
                        return filename;
                    }
                }
            }
        }
        
        return null;
    }

    /**
     * Parse filename from header value (Content-Disposition or Content-Type)
     */
    private String parseFilenameFromHeader(String headerValue) {
        if (headerValue == null) {
            return null;
        }
        
        // Look for filename parameter
        String[] parts = headerValue.split(";");
        for (String part : parts) {
            String trimmedPart = part.trim();
            if (trimmedPart.toLowerCase().startsWith("filename=")) {
                String filename = trimmedPart.substring(9); // Remove "filename="
                // Remove quotes if present
                if (filename.startsWith("\"") && filename.endsWith("\"")) {
                    filename = filename.substring(1, filename.length() - 1);
                }
                return filename;
            } else if (trimmedPart.toLowerCase().startsWith("filename*=")) {
                // Handle RFC 2231 encoded filenames
                String filename = trimmedPart.substring(10); // Remove "filename*="
                return decodeRFC2231Filename(filename);
            }
        }
        
        return null;
    }

    /**
     * Decode RFC 2231 encoded filename
     */
    private String decodeRFC2231Filename(String encodedFilename) {
        try {
            if (encodedFilename.contains("''")) {
                // Format: charset'language'encoded-value
                String[] parts = encodedFilename.split("''", 2);
                if (parts.length == 2) {
                    String charset = parts[0];
                    String encodedValue = parts[1];
                    
                    // URL decode the encoded value
                    String decodedValue = java.net.URLDecoder.decode(encodedValue, charset.isEmpty() ? "UTF-8" : charset);
                    return decodedValue;
                }
            }
            // If not in RFC 2231 format, return as-is after removing quotes
            if (encodedFilename.startsWith("\"") && encodedFilename.endsWith("\"")) {
                return encodedFilename.substring(1, encodedFilename.length() - 1);
            }
            return encodedFilename;
        } catch (Exception e) {
            LOG.warn("Failed to decode RFC 2231 filename: " + encodedFilename, e);
            return encodedFilename;
        }
    }

    /**
     * Create EmailAttachment from MessagePart
     */
    private com.example.model.EmailAttachment createAttachment(String messageId, MessagePart part) {
        try {
            String filename = getFilename(part);
            if (filename == null) {
                // Generate a default filename if none is found
                filename = "attachment_" + System.currentTimeMillis();
                if (part.getMimeType() != null) {
                    String extension = getFileExtensionFromMimeType(part.getMimeType());
                    if (extension != null) {
                        filename += "." + extension;
                    }
                }
            }
            
            String mimeType = part.getMimeType();
            if (mimeType == null) {
                mimeType = "application/octet-stream"; // Default MIME type
            }
            
            Long size = null;
            String attachmentId = null;
            
            if (part.getBody() != null) {
                Integer sizeInt = part.getBody().getSize();
                size = sizeInt != null ? sizeInt.longValue() : null;
                attachmentId = part.getBody().getAttachmentId();
            }
            
            // If no attachment ID, generate one from part ID or use a default
            if (attachmentId == null) {
                attachmentId = part.getPartId() != null ? part.getPartId() : "unknown";
            }
            
            com.example.model.EmailAttachment attachment = new com.example.model.EmailAttachment(
                    attachmentId, filename, mimeType, size, messageId);
            
            // Download the attachment data if configured to do so
            if (shouldDownloadAttachment(size)) {
                byte[] attachmentData = downloadAttachmentData(messageId, attachmentId, part);
                if (attachmentData != null) {
                    attachment.setData(attachmentData);
                    LOG.debug("Downloaded attachment data: " + attachmentData.length + " bytes");
                }
            } else {
                LOG.debug("Skipping attachment download - size: " + size + ", autoDownload: " + 
                         getAttachmentConfig().autoDownload() + ", maxSize: " + getAttachmentConfig().maxSize());
            }
            
            LOG.debug("Created attachment: " + attachment);
            return attachment;
            
        } catch (Exception e) {
            LOG.error("Error creating attachment from message part", e);
            return null;
        }
    }

    /**
     * Determine if an attachment should be downloaded automatically
     */
    private boolean shouldDownloadAttachment(Long size) {
        try {
            GmailConfig.AttachmentConfig attachmentConfig = getAttachmentConfig();
            
            // Check if auto-download is enabled
            if (!attachmentConfig.autoDownload()) {
                return false;
            }
            
            // Check size limit if size is known
            if (size != null && size > attachmentConfig.maxSize()) {
                LOG.info("Skipping download of large attachment: " + size + " bytes (max: " + attachmentConfig.maxSize() + ")");
                return false;
            }
            
            return true;
        } catch (Exception e) {
            LOG.warn("Error checking attachment config, defaulting to no download", e);
            return false;
        }
    }

    /**
     * Get attachment configuration with defaults
     */
    private GmailConfig.AttachmentConfig getAttachmentConfig() {
        try {
            return config.attachment();
        } catch (Exception e) {
            LOG.warn("Error getting attachment config, using defaults", e);
            // Return default configuration
            return new GmailConfig.AttachmentConfig() {
                @Override
                public boolean autoDownload() {
                    return false; // Default to false for performance
                }
                
                @Override
                public long maxSize() {
                    return 10485760L; // 10MB default
                }
            };
        }
    }

    /**
     * Download attachment data from Gmail
     */
    private byte[] downloadAttachmentData(String messageId, String attachmentId, MessagePart part) {
        try {
            Gmail service = getGmailService();
            
            // First, try to get data directly from the part body if it's embedded
            if (part.getBody() != null && part.getBody().getData() != null) {
                LOG.debug("Extracting embedded attachment data");
                return Base64.getUrlDecoder().decode(part.getBody().getData());
            }
            
            // If not embedded, download using attachment ID
            if (attachmentId != null && !attachmentId.equals("unknown")) {
                LOG.debug("Downloading attachment via Gmail API: messageId=" + messageId + ", attachmentId=" + attachmentId);
                
                MessagePartBody attachmentPart = service.users().messages().attachments()
                        .get("me", messageId, attachmentId)
                        .execute();
                
                if (attachmentPart != null && attachmentPart.getData() != null) {
                    return Base64.getUrlDecoder().decode(attachmentPart.getData());
                }
            }
            
            LOG.warn("Could not download attachment data for messageId=" + messageId + ", attachmentId=" + attachmentId);
            return null;
            
        } catch (Exception e) {
            LOG.error("Error downloading attachment data for messageId=" + messageId + ", attachmentId=" + attachmentId, e);
            return null;
        }
    }

    /**
     * Download a specific attachment by message ID and attachment ID
     * This is a public method that can be used by REST endpoints
     */
    public byte[] downloadAttachment(String messageId, String attachmentId) {
        try {
            Gmail service = getGmailService();
            LOG.info("Downloading attachment: messageId=" + messageId + ", attachmentId=" + attachmentId);
            
            MessagePartBody attachmentPart = service.users().messages().attachments()
                    .get("me", messageId, attachmentId)
                    .execute();
            
            if (attachmentPart != null && attachmentPart.getData() != null) {
                byte[] data = Base64.getUrlDecoder().decode(attachmentPart.getData());
                LOG.info("Successfully downloaded attachment: " + data.length + " bytes");
                return data;
            }
            
            LOG.warn("Attachment not found or has no data: messageId=" + messageId + ", attachmentId=" + attachmentId);
            return null;
            
        } catch (Exception e) {
            LOG.error("Error downloading attachment: messageId=" + messageId + ", attachmentId=" + attachmentId, e);
            throw new RuntimeException("Failed to download attachment", e);
        }
    }

    /**
     * Write an email message to an .eml file
     * 
     * @param messageId The Gmail message ID
     * @param outputPath The path where to save the .eml file
     * @return The path of the created .eml file
     */
    public String writeEmailToEmlFile(String messageId, String outputPath) {
        try {
            Gmail service = getGmailService();
            LOG.info("Writing email to EML file: messageId=" + messageId + ", outputPath=" + outputPath);
            
            // Get the raw message
            com.google.api.services.gmail.model.Message message = service.users().messages()
                    .get("me", messageId)
                    .setFormat("raw")
                    .execute();
            
            if (message.getRaw() == null) {
                throw new RuntimeException("No raw data available for message: " + messageId);
            }
            
            // Decode the raw message data
            byte[] rawData = Base64.getUrlDecoder().decode(message.getRaw());
            
            // Write to file
            java.nio.file.Path filePath = java.nio.file.Paths.get(outputPath);
            java.nio.file.Files.createDirectories(filePath.getParent());
            java.nio.file.Files.write(filePath, rawData);
            
            LOG.info("Successfully wrote email to EML file: " + filePath.toAbsolutePath());
            return filePath.toAbsolutePath().toString();
            
        } catch (Exception e) {
            LOG.error("Error writing email to EML file: messageId=" + messageId, e);
            throw new RuntimeException("Failed to write email to EML file", e);
        }
    }

    /**
     * Write an email message with attachments to an .eml file using our parsed data
     * This method reconstructs the email with attachments from our parsed EmailMessage
     * 
     * @param emailMessage The parsed email message with attachments
     * @param outputPath The path where to save the .eml file
     * @return The path of the created .eml file
     */
    public String writeEmailWithAttachmentsToEmlFile(com.example.model.EmailMessage emailMessage, String outputPath) {
        try {
            LOG.info("Writing email with attachments to EML file: messageId=" + emailMessage.getId() + 
                    ", attachments=" + (emailMessage.getAttachments() != null ? emailMessage.getAttachments().size() : 0));
            
            // Create a new MimeMessage with explicit session configuration
            Properties props = new Properties();
            props.put("mail.mime.allowutf8", "true");
            Session session = Session.getInstance(props, null);
            MimeMessage mimeMessage = new MimeMessage(session);
            
            // Set headers
            if (emailMessage.getFrom() != null) {
                mimeMessage.setFrom(new InternetAddress(emailMessage.getFrom()));
            }
            if (emailMessage.getTo() != null) {
                mimeMessage.setRecipients(jakarta.mail.Message.RecipientType.TO, 
                                        InternetAddress.parse(emailMessage.getTo()));
            }
            if (emailMessage.getSubject() != null) {
                mimeMessage.setSubject(emailMessage.getSubject());
            }
            if (emailMessage.getDate() != null) {
                try {
                    // Try multiple date formats that Gmail might use
                    java.util.Date date = parseEmailDate(emailMessage.getDate());
                    if (date != null) {
                        mimeMessage.setSentDate(date);
                    }
                } catch (Exception e) {
                    LOG.warn("Could not parse date: " + emailMessage.getDate(), e);
                }
            }
            
            // Create the email content
            if (emailMessage.getAttachments() == null || emailMessage.getAttachments().isEmpty()) {
                // Simple email without attachments
                if (emailMessage.getBody() != null) {
                    // Detect if the body is HTML or plain text
                    if (emailMessage.getBody().toLowerCase().contains("<html") || 
                        emailMessage.getBody().toLowerCase().contains("<!doctype")) {
                        mimeMessage.setContent(emailMessage.getBody(), "text/html; charset=utf-8");
                    } else {
                        mimeMessage.setText(emailMessage.getBody(), "utf-8");
                    }
                }
            } else {
                // Email with attachments - create multipart
                MimeMultipart multipart = new MimeMultipart();
                
                // Add the body part
                if (emailMessage.getBody() != null && !emailMessage.getBody().isEmpty()) {
                    MimeBodyPart bodyPart = new MimeBodyPart();
                    if (emailMessage.getBody().toLowerCase().contains("<html") || 
                        emailMessage.getBody().toLowerCase().contains("<!doctype")) {
                        bodyPart.setContent(emailMessage.getBody(), "text/html; charset=utf-8");
                    } else {
                        bodyPart.setText(emailMessage.getBody(), "utf-8");
                    }
                    multipart.addBodyPart(bodyPart);
                }
                
                // Add attachment parts
                for (com.example.model.EmailAttachment attachment : emailMessage.getAttachments()) {
                    MimeBodyPart attachmentPart = new MimeBodyPart();
                    
                    // Get attachment data
                    byte[] attachmentData = attachment.getData();
                    if (attachmentData == null) {
                        // Download the attachment if not already downloaded
                        LOG.info("Downloading attachment for EML: " + attachment.getFilename());
                        attachmentData = downloadAttachment(emailMessage.getId(), attachment.getAttachmentId());
                    }
                    
                    if (attachmentData != null) {
                        // Create data source from byte array
                        jakarta.activation.DataSource dataSource = new jakarta.mail.util.ByteArrayDataSource(
                                attachmentData, attachment.getMimeType());
                        attachmentPart.setDataHandler(new jakarta.activation.DataHandler(dataSource));
                        attachmentPart.setFileName(attachment.getFilename());
                        attachmentPart.setDisposition(MimeBodyPart.ATTACHMENT);
                        
                        multipart.addBodyPart(attachmentPart);
                        LOG.debug("Added attachment to EML: " + attachment.getFilename() + 
                                 " (" + attachmentData.length + " bytes)");
                    } else {
                        LOG.warn("Could not get data for attachment: " + attachment.getFilename());
                    }
                }
                
                mimeMessage.setContent(multipart);
            }
            
            // Save headers to preserve original message properties
            mimeMessage.saveChanges();
            
            // Write to file
            java.nio.file.Path filePath = java.nio.file.Paths.get(outputPath);
            java.nio.file.Files.createDirectories(filePath.getParent());
            
            try (java.io.FileOutputStream fos = new java.io.FileOutputStream(filePath.toFile())) {
                mimeMessage.writeTo(fos);
            }
            
            LOG.info("Successfully wrote email with attachments to EML file: " + filePath.toAbsolutePath());
            return filePath.toAbsolutePath().toString();
            
        } catch (Exception e) {
            LOG.error("Error writing email with attachments to EML file", e);
            throw new RuntimeException("Failed to write email with attachments to EML file", e);
        }
    }

    /**
     * Write multiple emails to .eml files in a directory with attachments saved separately
     * 
     * @param query Gmail search query to find emails
     * @param maxResults Maximum number of emails to export
     * @param outputDirectory Directory where to save the .eml files
     * @param includeAttachments Whether to include attachments in the .eml files
     * @param saveAttachmentsSeparately Whether to save attachments as separate files
     * @return List of paths to the created .eml files
     */
    public List<String> exportEmailsToEmlFiles(String query, int maxResults, String outputDirectory, boolean includeAttachments, boolean saveAttachmentsSeparately) {
        try {
            LOG.info("Exporting emails to EML files: query=" + query + ", maxResults=" + maxResults + 
                    ", directory=" + outputDirectory + ", includeAttachments=" + includeAttachments + 
                    ", saveAttachmentsSeparately=" + saveAttachmentsSeparately);
            
            List<String> createdFiles = new ArrayList<>();
            
            // Get emails
            List<com.example.model.EmailMessage> emails;
            if (includeAttachments || saveAttachmentsSeparately) {
                emails = listMessagesWithAttachments(query, maxResults);
            } else {
                emails = listMessages(query, maxResults);
            }
            
            // Create output directory
            java.nio.file.Path outputDir = java.nio.file.Paths.get(outputDirectory);
            java.nio.file.Files.createDirectories(outputDir);
            
            // Process each email
            for (int i = 0; i < emails.size(); i++) {
                com.example.model.EmailMessage email = emails.get(i);
                
                // Create a safe filename
                String subject = email.getSubject() != null ? email.getSubject() : "No Subject";
                String safeSubject = subject.replaceAll("[^a-zA-Z0-9._-]", "_");
                if (safeSubject.length() > 50) {
                    safeSubject = safeSubject.substring(0, 50);
                }
                
                String baseFilename = String.format("%03d_%s_%s", 
                        i + 1, email.getId(), safeSubject);
                String emlFilePath = outputDir.resolve(baseFilename + ".eml").toString();
                
                try {
                    String createdFile;
                    
                    if (saveAttachmentsSeparately && email.getAttachments() != null && !email.getAttachments().isEmpty()) {
                        // Save attachments as separate files and create EML without attachments
                        List<String> attachmentPaths = saveAttachmentsToFiles(email, outputDir, baseFilename);
                        createdFiles.addAll(attachmentPaths);
                        
                        // Create EML without attachments for cleaner structure
                        createdFile = writeEmailToEmlFile(email.getId(), emlFilePath);
                    } else if (includeAttachments && email.getAttachments() != null && !email.getAttachments().isEmpty()) {
                        // Embed attachments in EML file
                        createdFile = writeEmailWithAttachmentsToEmlFile(email, emlFilePath);
                    } else {
                        // Use raw format for better fidelity when no attachments processing needed
                        createdFile = writeEmailToEmlFile(email.getId(), emlFilePath);
                    }
                    
                    createdFiles.add(createdFile);
                    LOG.info("Exported email " + (i + 1) + "/" + emails.size() + ": " + baseFilename);
                } catch (Exception e) {
                    LOG.error("Failed to export email " + email.getId() + ": " + e.getMessage(), e);
                    // Continue with next email
                }
            }
            
            LOG.info("Successfully exported " + createdFiles.size() + " files (emails + attachments)");
            return createdFiles;
            
        } catch (Exception e) {
            LOG.error("Error exporting emails to EML files", e);
            throw new RuntimeException("Failed to export emails to EML files", e);
        }
    }

    /**
     * Legacy method for backward compatibility
     */
    public List<String> exportEmailsToEmlFiles(String query, int maxResults, String outputDirectory, boolean includeAttachments) {
        return exportEmailsToEmlFiles(query, maxResults, outputDirectory, includeAttachments, false);
    }

    /**
     * Save attachments from an email as separate files with correct extensions
     * 
     * @param email The email message with attachments
     * @param outputDir The directory to save attachments
     * @param baseFilename Base filename for the email (used for attachment naming)
     * @return List of paths to saved attachment files
     */
    public List<String> saveAttachmentsToFiles(com.example.model.EmailMessage email, java.nio.file.Path outputDir, String baseFilename) {
        List<String> attachmentPaths = new ArrayList<>();
        
        if (email.getAttachments() == null || email.getAttachments().isEmpty()) {
            return attachmentPaths;
        }
        
        try {
            // Create attachments subdirectory
            java.nio.file.Path attachmentsDir = outputDir.resolve(baseFilename + "_attachments");
            java.nio.file.Files.createDirectories(attachmentsDir);
            
            for (int j = 0; j < email.getAttachments().size(); j++) {
                com.example.model.EmailAttachment attachment = email.getAttachments().get(j);
                
                try {
                    // Get attachment data
                    byte[] attachmentData = attachment.getData();
                    if (attachmentData == null) {
                        LOG.info("Downloading attachment: " + attachment.getFilename());
                        attachmentData = downloadAttachment(email.getId(), attachment.getAttachmentId());
                        if (attachmentData != null) {
                            attachment.setData(attachmentData);
                        }
                    }
                    
                    if (attachmentData != null) {
                        // Determine file extension from MIME type and filename
                        String filename = determineAttachmentFilename(attachment, j + 1);
                        java.nio.file.Path attachmentPath = attachmentsDir.resolve(filename);
                        
                        // Write attachment to file
                        java.nio.file.Files.write(attachmentPath, attachmentData);
                        attachmentPaths.add(attachmentPath.toAbsolutePath().toString());
                        
                        LOG.info("Saved attachment: " + filename + " (" + attachmentData.length + " bytes, " + 
                                attachment.getMimeType() + ")");
                    } else {
                        LOG.warn("Could not download attachment: " + attachment.getFilename());
                    }
                } catch (Exception e) {
                    LOG.error("Error saving attachment: " + attachment.getFilename(), e);
                    // Continue with next attachment
                }
            }
            
        } catch (Exception e) {
            LOG.error("Error creating attachments directory", e);
        }
        
        return attachmentPaths;
    }

    /**
     * Determine the correct filename for an attachment based on MIME type and original filename
     * 
     * @param attachment The attachment object
     * @param sequence Sequence number for the attachment
     * @return Appropriate filename with correct extension
     */
    private String determineAttachmentFilename(com.example.model.EmailAttachment attachment, int sequence) {
        String originalFilename = attachment.getFilename();
        String mimeType = attachment.getMimeType();
        
        // If we have a good original filename with extension, use it
        if (originalFilename != null && !originalFilename.isEmpty() && originalFilename.contains(".")) {
            // Clean the filename for filesystem safety
            String safeFilename = originalFilename.replaceAll("[^a-zA-Z0-9._-]", "_");
            return String.format("%02d_%s", sequence, safeFilename);
        }
        
        // Otherwise, create filename from MIME type
        String extension = getFileExtensionFromMimeType(mimeType);
        if (extension == null) {
            extension = "bin"; // Default for unknown types
        }
        
        String baseName = originalFilename != null && !originalFilename.isEmpty() 
            ? originalFilename.replaceAll("[^a-zA-Z0-9._-]", "_")
            : "attachment";
            
        return String.format("%02d_%s.%s", sequence, baseName, extension);
    }

    /**
     * Export a single email with attachments saved separately
     * 
     * @param messageId Gmail message ID
     * @param outputDirectory Directory to save files
     * @param baseFilename Base filename (without extension)
     * @return Map containing paths to created files
     */
    public java.util.Map<String, Object> exportSingleEmailWithSeparateAttachments(String messageId, String outputDirectory, String baseFilename) {
        try {
            LOG.info("Exporting single email with separate attachments: messageId=" + messageId);
            
            // Get email with attachments
            com.example.model.EmailMessage email = getMessage(messageId);
            if (email.getAttachments() != null) {
                for (com.example.model.EmailAttachment attachment : email.getAttachments()) {
                    if (attachment.getData() == null && attachment.getAttachmentId() != null) {
                        byte[] data = downloadAttachment(messageId, attachment.getAttachmentId());
                        if (data != null) {
                            attachment.setData(data);
                        }
                    }
                }
            }
            
            java.nio.file.Path outputDir = java.nio.file.Paths.get(outputDirectory);
            java.nio.file.Files.createDirectories(outputDir);
            
            // Save EML file
            String emlPath = outputDir.resolve(baseFilename + ".eml").toString();
            String createdEmlPath = writeEmailToEmlFile(messageId, emlPath);
            
            // Save attachments separately
            List<String> attachmentPaths = saveAttachmentsToFiles(email, outputDir, baseFilename);
            
            java.util.Map<String, Object> result = new java.util.HashMap<>();
            result.put("emlFile", createdEmlPath);
            result.put("attachmentFiles", attachmentPaths);
            result.put("attachmentCount", attachmentPaths.size());
            
            LOG.info("Successfully exported email with " + attachmentPaths.size() + " separate attachments");
            return result;
            
        } catch (Exception e) {
            LOG.error("Error exporting single email with separate attachments", e);
            throw new RuntimeException("Failed to export email with separate attachments", e);
        }
    }

    /**
     * Parse email date string with multiple format attempts
     * Gmail can return dates in various formats, so we try several patterns
     */
    private java.util.Date parseEmailDate(String dateString) {
        if (dateString == null || dateString.trim().isEmpty()) {
            return null;
        }
        
        // Common date formats used by Gmail/email systems
        String[] dateFormats = {
            "EEE, dd MMM yyyy HH:mm:ss Z",        // RFC 2822: "Tue, 5 Aug 2025 19:35:48 +0000"
            "EEE, d MMM yyyy HH:mm:ss Z",         // RFC 2822 with single digit day
            "dd MMM yyyy HH:mm:ss Z",             // Without day of week
            "d MMM yyyy HH:mm:ss Z",              // Single digit day, no day of week
            "yyyy-MM-dd HH:mm:ss Z",              // ISO format with timezone
            "yyyy-MM-dd'T'HH:mm:ss'Z'",          // ISO 8601 UTC
            "yyyy-MM-dd'T'HH:mm:ssZ",            // ISO 8601 with timezone
            "yyyy-MM-dd'T'HH:mm:ss.SSSZ",       // ISO 8601 with milliseconds
            "EEE MMM dd HH:mm:ss yyyy",          // UNIX date format
        };
        
        for (String format : dateFormats) {
            try {
                java.text.SimpleDateFormat sdf = new java.text.SimpleDateFormat(format, java.util.Locale.ENGLISH);
                sdf.setTimeZone(java.util.TimeZone.getTimeZone("UTC"));
                return sdf.parse(dateString);
            } catch (java.text.ParseException e) {
                // Continue to next format
            }
        }
        
        // If all formats fail, try with lenient parsing
        try {
            java.text.SimpleDateFormat sdf = new java.text.SimpleDateFormat("EEE, dd MMM yyyy HH:mm:ss Z", java.util.Locale.ENGLISH);
            sdf.setLenient(true);
            return sdf.parse(dateString);
        } catch (java.text.ParseException e) {
            LOG.warn("Could not parse date with any known format: " + dateString);
            return null;
        }
    }

    /**
     * Get file extension from MIME type
     */
    private String getFileExtensionFromMimeType(String mimeType) {
        if (mimeType == null) {
            return null;
        }
        
        switch (mimeType.toLowerCase()) {
            // Text files
            case "text/plain":
                return "txt";
            case "text/html":
                return "html";
            case "text/css":
                return "css";
            case "text/javascript":
                return "js";
            case "text/csv":
                return "csv";
            case "text/xml":
                return "xml";
            case "text/rtf":
                return "rtf";
            
            // Images
            case "image/jpeg":
                return "jpg";
            case "image/jpg":
                return "jpg";
            case "image/png":
                return "png";
            case "image/gif":
                return "gif";
            case "image/bmp":
                return "bmp";
            case "image/webp":
                return "webp";
            case "image/svg+xml":
                return "svg";
            case "image/tiff":
                return "tiff";
            case "image/ico":
                return "ico";
            
            // Documents
            case "application/pdf":
                return "pdf";
            case "application/msword":
                return "doc";
            case "application/vnd.openxmlformats-officedocument.wordprocessingml.document":
                return "docx";
            case "application/vnd.ms-excel":
                return "xls";
            case "application/vnd.openxmlformats-officedocument.spreadsheetml.sheet":
                return "xlsx";
            case "application/vnd.ms-powerpoint":
                return "ppt";
            case "application/vnd.openxmlformats-officedocument.presentationml.presentation":
                return "pptx";
            case "application/rtf":
                return "rtf";
            case "application/vnd.oasis.opendocument.text":
                return "odt";
            case "application/vnd.oasis.opendocument.spreadsheet":
                return "ods";
            case "application/vnd.oasis.opendocument.presentation":
                return "odp";
            
            // Archives
            case "application/zip":
                return "zip";
            case "application/x-zip-compressed":
                return "zip";
            case "application/x-rar-compressed":
                return "rar";
            case "application/x-7z-compressed":
                return "7z";
            case "application/gzip":
                return "gz";
            case "application/x-tar":
                return "tar";
            
            // Audio
            case "audio/mpeg":
                return "mp3";
            case "audio/wav":
                return "wav";
            case "audio/ogg":
                return "ogg";
            case "audio/aac":
                return "aac";
            case "audio/flac":
                return "flac";
            
            // Video
            case "video/mp4":
                return "mp4";
            case "video/mpeg":
                return "mpeg";
            case "video/quicktime":
                return "mov";
            case "video/x-msvideo":
                return "avi";
            case "video/webm":
                return "webm";
            
            // Other applications
            case "application/json":
                return "json";
            case "application/xml":
                return "xml";
            case "application/javascript":
                return "js";
            case "application/x-executable":
                return "exe";
            case "application/x-java-archive":
                return "jar";
            case "application/vnd.android.package-archive":
                return "apk";
            
            default:
                return null;
        }
    }
}
