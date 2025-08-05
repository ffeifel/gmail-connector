package com.example.model;

import com.fasterxml.jackson.annotation.JsonProperty;
import java.util.List;
import java.util.ArrayList;

public class EmailMessage {
    
    @JsonProperty("id")
    private String id;
    
    @JsonProperty("threadId")
    private String threadId;
    
    @JsonProperty("from")
    private String from;
    
    @JsonProperty("to")
    private String to;
    
    @JsonProperty("subject")
    private String subject;
    
    @JsonProperty("body")
    private String body;
    
    @JsonProperty("date")
    private String date;
    
    @JsonProperty("attachments")
    private List<EmailAttachment> attachments;
    
    // Constructors
    public EmailMessage() {
    }
    
    public EmailMessage(String id, String threadId, String from, String to, String subject, String body, String date) {
        this.id = id;
        this.threadId = threadId;
        this.from = from;
        this.to = to;
        this.subject = subject;
        this.body = body;
        this.date = date;
    }
    
    // Getters and Setters
    public String getId() {
        return id;
    }
    
    public void setId(String id) {
        this.id = id;
    }
    
    public String getThreadId() {
        return threadId;
    }
    
    public void setThreadId(String threadId) {
        this.threadId = threadId;
    }
    
    public String getFrom() {
        return from;
    }
    
    public void setFrom(String from) {
        this.from = from;
    }
    
    public String getTo() {
        return to;
    }
    
    public void setTo(String to) {
        this.to = to;
    }
    
    public String getSubject() {
        return subject;
    }
    
    public void setSubject(String subject) {
        this.subject = subject;
    }
    
    public String getBody() {
        return body;
    }
    
    public void setBody(String body) {
        this.body = body;
    }
    
    public String getDate() {
        return date;
    }
    
    public void setDate(String date) {
        this.date = date;
    }
    
    public List<EmailAttachment> getAttachments() {
        return attachments;
    }
    
    public void setAttachments(List<EmailAttachment> attachments) {
        this.attachments = attachments;
    }
    
    @Override
    public String toString() {
        return "EmailMessage{" +
                "id='" + id + '\'' +
                ", threadId='" + threadId + '\'' +
                ", from='" + from + '\'' +
                ", to='" + to + '\'' +
                ", subject='" + subject + '\'' +
                ", body='" + body + '\'' +
                ", date='" + date + '\'' +
                ", attachments=" + attachments +
                '}';
    }
}
