package io.github.itech_mm.apiro.spec;

import java.util.Objects;

public final class ErrorResponse {
    private String exception;
    private Integer status;
    private String contentType;
    private Schema schema;
    private Handler handler;

    public String getException() {
        return exception;
    }

    public ErrorResponse setException(String exception) {
        this.exception = exception;
        return this;
    }

    public Integer getStatus() {
        return status;
    }

    public ErrorResponse setStatus(Integer status) {
        this.status = status;
        return this;
    }

    public String getContentType() {
        return contentType;
    }

    public ErrorResponse setContentType(String contentType) {
        this.contentType = contentType;
        return this;
    }

    public Schema getSchema() {
        return schema;
    }

    public ErrorResponse setSchema(Schema schema) {
        this.schema = schema;
        return this;
    }

    public Handler getHandler() {
        return handler;
    }

    public ErrorResponse setHandler(Handler handler) {
        this.handler = handler;
        return this;
    }

    @Override
    public boolean equals(Object o) {
        if (this == o) {
            return true;
        }
        if (!(o instanceof ErrorResponse)) {
            return false;
        }
        ErrorResponse other = (ErrorResponse) o;
        return Objects.equals(exception, other.exception)
                && Objects.equals(status, other.status)
                && Objects.equals(contentType, other.contentType)
                && Objects.equals(schema, other.schema)
                && Objects.equals(handler, other.handler);
    }

    @Override
    public int hashCode() {
        return Objects.hash(exception, status, contentType, schema, handler);
    }

    @Override
    public String toString() {
        return "ErrorResponse{" +
                "exception=" + exception +
                ", status=" + status +
                ", contentType=" + contentType +
                ", schema=" + schema +
                ", handler=" + handler +
                "}";
    }
}
