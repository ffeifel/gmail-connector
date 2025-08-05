package com.example;

import com.example.model.EmailMessage;
import com.example.model.SendEmailRequest;
import com.example.service.GmailService;
import jakarta.inject.Inject;
import jakarta.validation.Valid;
import jakarta.ws.rs.*;
import jakarta.ws.rs.core.MediaType;
import jakarta.ws.rs.core.Response;
import org.jboss.logging.Logger;

import java.util.List;
import java.util.Map;

@Path("/email")
@Produces(MediaType.APPLICATION_JSON)
@Consumes(MediaType.APPLICATION_JSON)
public class EmailResource {

    private static final Logger LOG = Logger.getLogger(EmailResource.class);

    @Inject
    GmailService gmailService;

    @GET
    @Path("/hello")
    @Produces(MediaType.TEXT_PLAIN)
    public String hello() {
        return "Gmail Connector API is running!";
    }

    /**
     * List emails from Gmail inbox
     * 
     * @param query Gmail search query (optional)
     * @param maxResults Maximum number of results (default: 10)
     * @return List of EmailMessage objects
     */
    @GET
    @Path("/list")
    public Response listEmails(@QueryParam("query") @DefaultValue("") String query,
                              @QueryParam("maxResults") @DefaultValue("10") int maxResults) {
        try {
            LOG.info("Listing emails with query: " + query + ", maxResults: " + maxResults);
            List<EmailMessage> messages = gmailService.listMessages(query, maxResults);
            return Response.ok(messages).build();
        } catch (Exception e) {
            LOG.error("Error listing emails", e);
            return Response.status(Response.Status.INTERNAL_SERVER_ERROR)
                    .entity(Map.of("error", "Failed to list emails: " + e.getMessage()))
                    .build();
        }
    }

    /**
     * Get a specific email by ID
     * 
     * @param messageId Gmail message ID
     * @return EmailMessage object
     */
    @GET
    @Path("/{messageId}")
    public Response getMessage(@PathParam("messageId") String messageId) {
        try {
            LOG.info("Getting message with ID: " + messageId);
            EmailMessage message = gmailService.getMessage(messageId);
            return Response.ok(message).build();
        } catch (Exception e) {
            LOG.error("Error getting message", e);
            return Response.status(Response.Status.INTERNAL_SERVER_ERROR)
                    .entity(Map.of("error", "Failed to get message: " + e.getMessage()))
                    .build();
        }
    }

    /**
     * Send an email
     * 
     * @param request SendEmailRequest containing to, subject, and body
     * @return Success response with message ID
     */
    @POST
    @Path("/send")
    public Response sendEmail(@Valid SendEmailRequest request) {
        try {
            LOG.info("Sending email to: " + request.getTo() + ", subject: " + request.getSubject());
            String messageId = gmailService.sendEmail(request.getTo(), request.getSubject(), request.getBody());
            return Response.ok(Map.of(
                    "success", true,
                    "messageId", messageId,
                    "message", "Email sent successfully"
            )).build();
        } catch (Exception e) {
            LOG.error("Error sending email", e);
            return Response.status(Response.Status.INTERNAL_SERVER_ERROR)
                    .entity(Map.of("error", "Failed to send email: " + e.getMessage()))
                    .build();
        }
    }

    /**
     * Get Gmail API status and authentication info
     */
    @GET
    @Path("/status")
    public Response getStatus() {
        try {
            // Try to list one message to check if authentication is working
            List<EmailMessage> messages = gmailService.listMessages("", 1);
            return Response.ok(Map.of(
                    "status", "connected",
                    "authenticated", true,
                    "message", "Gmail API is working properly"
            )).build();
        } catch (Exception e) {
            LOG.warn("Gmail API not authenticated or error occurred", e);
            return Response.ok(Map.of(
                    "status", "not_authenticated",
                    "authenticated", false,
                    "message", "Gmail API authentication required. Error: " + e.getMessage()
            )).build();
        }
    }

    /**
     * List emails with attachments downloaded
     * 
     * @param query Gmail search query (optional)
     * @param maxResults Maximum number of results (default: 10)
     * @return List of EmailMessage objects with attachments
     */
    @GET
    @Path("/list-with-attachments")
    public Response listEmailsWithAttachments(@QueryParam("query") @DefaultValue("") String query,
                                             @QueryParam("maxResults") @DefaultValue("10") int maxResults) {
        try {
            LOG.info("Listing emails with attachments - query: " + query + ", maxResults: " + maxResults);
            List<EmailMessage> messages = gmailService.listMessagesWithAttachments(query, maxResults);
            return Response.ok(messages).build();
        } catch (Exception e) {
            LOG.error("Error listing emails with attachments", e);
            return Response.status(Response.Status.INTERNAL_SERVER_ERROR)
                    .entity(Map.of("error", "Failed to list emails with attachments: " + e.getMessage()))
                    .build();
        }
    }

    /**
     * Download a specific attachment
     * 
     * @param messageId Gmail message ID
     * @param attachmentId Attachment ID
     * @return Attachment data as binary response
     */
    @GET
    @Path("/{messageId}/attachment/{attachmentId}")
    @Produces(MediaType.APPLICATION_OCTET_STREAM)
    public Response downloadAttachment(@PathParam("messageId") String messageId,
                                      @PathParam("attachmentId") String attachmentId) {
        try {
            LOG.info("Downloading attachment: messageId=" + messageId + ", attachmentId=" + attachmentId);
            byte[] data = gmailService.downloadAttachment(messageId, attachmentId);
            
            if (data == null) {
                return Response.status(Response.Status.NOT_FOUND)
                        .entity("Attachment not found")
                        .build();
            }
            
            return Response.ok(data)
                    .header("Content-Disposition", "attachment; filename=\"attachment\"")
                    .build();
            
        } catch (Exception e) {
            LOG.error("Error downloading attachment", e);
            return Response.status(Response.Status.INTERNAL_SERVER_ERROR)
                    .entity("Failed to download attachment: " + e.getMessage())
                    .build();
        }
    }

    /**
     * Export a single email to EML file
     * GET /email/{messageId}/export?outputPath=/path/to/file.eml&includeAttachments=true
     */
    @GET
    @Path("/{messageId}/export")
    public Response exportSingleEmail(@PathParam("messageId") String messageId,
                                      @QueryParam("outputPath") String outputPath,
                                      @QueryParam("includeAttachments") @DefaultValue("false") boolean includeAttachments) {
        try {
            LOG.info("Exporting single email to EML: messageId=" + messageId + 
                     ", outputPath=" + outputPath + ", includeAttachments=" + includeAttachments);
            
            if (outputPath == null || outputPath.trim().isEmpty()) {
                return Response.status(Response.Status.BAD_REQUEST)
                        .entity(Map.of("error", "outputPath parameter is required"))
                        .build();
            }
            
            String result;
            if (includeAttachments) {
                // Get the email with attachments and use reconstructed EML
                EmailMessage email = gmailService.getMessage(messageId);
                // Force download attachments if not already present
                if (email.getAttachments() != null) {
                    for (com.example.model.EmailAttachment attachment : email.getAttachments()) {
                        if (attachment.getData() == null && attachment.getAttachmentId() != null) {
                            byte[] data = gmailService.downloadAttachment(messageId, attachment.getAttachmentId());
                            if (data != null) {
                                attachment.setData(data);
                            }
                        }
                    }
                }
                result = gmailService.writeEmailWithAttachmentsToEmlFile(email, outputPath);
            } else {
                // Use raw email format for better fidelity
                result = gmailService.writeEmailToEmlFile(messageId, outputPath);
            }
            
            return Response.ok(Map.of(
                    "success", true,
                    "filePath", result,
                    "includeAttachments", includeAttachments
            )).build();
            
        } catch (Exception e) {
            LOG.error("Error exporting email to EML", e);
            return Response.status(Response.Status.INTERNAL_SERVER_ERROR)
                    .entity(Map.of("error", "Failed to export email to EML: " + e.getMessage()))
                    .build();
        }
    }

    /**
     * Export multiple emails to EML files
     * GET /email/export?query=has:attachment&maxResults=10&outputDirectory=/path/to/directory&includeAttachments=true&saveAttachmentsSeparately=true
     */
    @GET
    @Path("/export")
    public Response exportMultipleEmails(@QueryParam("query") @DefaultValue("") String query,
                                        @QueryParam("maxResults") @DefaultValue("10") int maxResults,
                                        @QueryParam("outputDirectory") String outputDirectory,
                                        @QueryParam("includeAttachments") @DefaultValue("false") boolean includeAttachments,
                                        @QueryParam("saveAttachmentsSeparately") @DefaultValue("false") boolean saveAttachmentsSeparately) {
        try {
            LOG.info("Exporting multiple emails to EML: query=" + query + 
                     ", maxResults=" + maxResults + ", outputDirectory=" + outputDirectory + 
                     ", includeAttachments=" + includeAttachments + ", saveAttachmentsSeparately=" + saveAttachmentsSeparately);
            
            if (outputDirectory == null || outputDirectory.trim().isEmpty()) {
                return Response.status(Response.Status.BAD_REQUEST)
                        .entity(Map.of("error", "outputDirectory parameter is required"))
                        .build();
            }
            
            List<String> createdFiles = gmailService.exportEmailsToEmlFiles(query, maxResults, outputDirectory, includeAttachments, saveAttachmentsSeparately);
            
            return Response.ok(Map.of(
                    "success", true,
                    "exportedFileCount", createdFiles.size(),
                    "files", createdFiles,
                    "query", query,
                    "includeAttachments", includeAttachments,
                    "saveAttachmentsSeparately", saveAttachmentsSeparately
            )).build();
            
        } catch (Exception e) {
            LOG.error("Error exporting emails to EML", e);
            return Response.status(Response.Status.INTERNAL_SERVER_ERROR)
                    .entity(Map.of("error", "Failed to export emails to EML: " + e.getMessage()))
                    .build();
        }
    }

    /**
     * Export a single email with attachments saved as separate files
     * GET /email/{messageId}/export-separate?outputDirectory=/path/to/directory&baseFilename=email_001
     */
    @GET
    @Path("/{messageId}/export-separate")
    public Response exportSingleEmailWithSeparateAttachments(@PathParam("messageId") String messageId,
                                                             @QueryParam("outputDirectory") String outputDirectory,
                                                             @QueryParam("baseFilename") String baseFilename) {
        try {
            LOG.info("Exporting single email with separate attachments: messageId=" + messageId + 
                     ", outputDirectory=" + outputDirectory + ", baseFilename=" + baseFilename);
            
            if (outputDirectory == null || outputDirectory.trim().isEmpty()) {
                return Response.status(Response.Status.BAD_REQUEST)
                        .entity(Map.of("error", "outputDirectory parameter is required"))
                        .build();
            }
            
            if (baseFilename == null || baseFilename.trim().isEmpty()) {
                baseFilename = "email_" + messageId;
            }
            
            java.util.Map<String, Object> result = gmailService.exportSingleEmailWithSeparateAttachments(messageId, outputDirectory, baseFilename);
            
            return Response.ok(Map.of(
                    "success", true,
                    "messageId", messageId,
                    "emlFile", result.get("emlFile"),
                    "attachmentFiles", result.get("attachmentFiles"),
                    "attachmentCount", result.get("attachmentCount")
            )).build();
            
        } catch (Exception e) {
            LOG.error("Error exporting email with separate attachments", e);
            return Response.status(Response.Status.INTERNAL_SERVER_ERROR)
                    .entity(Map.of("error", "Failed to export email with separate attachments: " + e.getMessage()))
                    .build();
        }
    }
}
