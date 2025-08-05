# Gmail Connector - Quarkus Application

This is a Quarkus application that provides a REST API to connect to Gmail and perform email operations like reading and sending emails.

## Prerequisites

1. **Java 21** - Make sure you have Java 21 installed
2. **Maven 3.6+** - For building the project
3. **Google Cloud Console Account** - To create OAuth 2.0 credentials

## Google OAuth 2.0 Setup

### 1. Create a Google Cloud Project

1. Go to the [Google Cloud Console](https://console.cloud.google.com/)
2. Create a new project or select an existing one
3. Enable the Gmail API:
   - Go to "APIs & Services" > "Library"
   - Search for "Gmail API"
   - Click on it and press "Enable"

### 2. Create OAuth 2.0 Credentials

1. Go to "APIs & Services" > "Credentials"
2. Click "Create Credentials" > "OAuth client ID"
3. Choose "Desktop application" as the application type
4. Give it a name (e.g., "Gmail Connector")
5. Download the credentials JSON file

### 3. Configure Environment Variables

Set the following environment variables with your OAuth 2.0 credentials:

```bash
export GOOGLE_CLIENT_ID="your-client-id.apps.googleusercontent.com"
export GOOGLE_CLIENT_SECRET="your-client-secret"
```

Alternatively, you can update the `application.yml` file directly with your credentials.

## Running the Application

### Development Mode

```bash
./mvnw compile quarkus:dev
```

### Production Mode

```bash
./mvnw package
java -jar target/quarkus-app/quarkus-run.jar
```

## API Endpoints

The application provides the following REST endpoints:

### 1. Health Check
```
GET /email/hello
```
Returns a simple status message.

### 2. Check Authentication Status
```
GET /email/status
```
Returns the authentication status and connection info.

### 3. List Emails
```
GET /email/list?query={search_query}&maxResults={number}
```

Parameters:
- `query` (optional): Gmail search query (e.g., "from:example@gmail.com", "subject:important")
- `maxResults` (optional): Maximum number of emails to return (default: 10)

Example:
```bash
curl "http://localhost:8080/email/list?query=is:unread&maxResults=5"
```

### 4. Get Specific Email
```
GET /email/{messageId}
```

Example:
```bash
curl "http://localhost:8080/email/1234567890abcdef"
```

### 5. Send Email
```
POST /email/send
Content-Type: application/json

{
  "to": "recipient@example.com",
  "subject": "Test Subject",
  "body": "This is the email body"
}
```

Example:
```bash
curl -X POST "http://localhost:8080/email/send" \
  -H "Content-Type: application/json" \
  -d '{
    "to": "recipient@example.com",
    "subject": "Hello from Gmail Connector",
    "body": "This is a test email sent through the Gmail API!"
  }'
```

## Authentication Process

When you first run the application and make an API call:

1. The application will open a web browser for Google OAuth authentication
2. Log in with your Google account
3. Grant the requested permissions
4. The authentication token will be stored locally in the `tokens` directory
5. Subsequent API calls will use the stored token

## Gmail Search Query Examples

You can use Gmail's search syntax in the `query` parameter:

- `is:unread` - Unread emails
- `from:example@gmail.com` - Emails from specific sender
- `subject:important` - Emails with "important" in subject
- `has:attachment` - Emails with attachments
- `after:2023/12/01` - Emails after specific date
- `label:inbox` - Emails in inbox

## Configuration

### Application Properties (application.yml)

```yaml
gmail:
  client-id: "${GOOGLE_CLIENT_ID:your-client-id.apps.googleusercontent.com}"
  client-secret: "${GOOGLE_CLIENT_SECRET:your-client-secret}"
  redirect-uri: "http://localhost:8080/oauth2callback"
  scopes:
    - "https://www.googleapis.com/auth/gmail.readonly"
    - "https://www.googleapis.com/auth/gmail.send"
    - "https://www.googleapis.com/auth/gmail.compose"
  application-name: "Gmail Connector"
  tokens-directory-path: "tokens"
```

### OAuth Scopes

The application requests the following Gmail permissions:
- `gmail.readonly` - Read emails
- `gmail.send` - Send emails
- `gmail.compose` - Compose emails

## Troubleshooting

### Authentication Issues

1. **"Error: redirect_uri_mismatch"**
   - Make sure your OAuth client is configured as "Desktop application"
   - Check that the redirect URI matches the configuration

2. **"Error: access_denied"**
   - Ensure you grant all requested permissions during OAuth flow
   - Check that Gmail API is enabled in Google Cloud Console

3. **"Error: invalid_client"**
   - Verify your client ID and client secret are correct
   - Make sure environment variables are properly set

### Token Issues

1. **Expired tokens**
   - Delete the `tokens` directory and re-authenticate
   - The application will automatically refresh tokens when possible

2. **Permission changes**
   - If you modify scopes, delete the `tokens` directory
   - Re-authenticate to get tokens with new permissions

## Development

### Project Structure

```
src/main/java/com/example/
├── EmailResource.java          # REST API endpoints
├── GmailConfig.java           # Configuration mapping
├── model/
│   ├── EmailMessage.java      # Email message model
│   └── SendEmailRequest.java  # Send email request model
└── service/
    └── GmailService.java      # Gmail API service
```

### Building

```bash
./mvnw clean package
```

### Testing

```bash
./mvnw test
```

## Docker

### Build Docker Image

```bash
./mvnw package -Dquarkus.native.container-build=true
```

### Run in Container

```bash
docker build -f src/main/docker/Dockerfile.jvm -t gmail-connector .
docker run -i --rm -p 8080:8080 \
  -e GOOGLE_CLIENT_ID="your-client-id" \
  -e GOOGLE_CLIENT_SECRET="your-client-secret" \
  gmail-connector
```

## Security Considerations

1. **Credentials Storage**: Never commit OAuth credentials to version control
2. **Token Security**: The `tokens` directory contains sensitive authentication data
3. **HTTPS**: Use HTTPS in production environments
4. **Scope Limitation**: Only request the Gmail scopes you actually need

## Contributing

1. Fork the repository
2. Create a feature branch
3. Make your changes
4. Add tests if applicable
5. Submit a pull request

## License

This project is licensed under the MIT License.
