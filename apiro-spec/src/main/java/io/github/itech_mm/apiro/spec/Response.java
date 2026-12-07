package io.github.itech_mm.apiro.spec;

import java.util.Objects;

public final class Response {
    public static final int MIN_STATUS = 100;
    public static final int MAX_STATUS = 599;

    private int status;
    private String contentType;
    private Schema schema;

    public int getStatus() {
        return status;
    }

    public Response setStatus(int status) {
        this.status = status;
        return this;
    }

    public String getContentType() {
        return contentType;
    }

    public Response setContentType(String contentType) {
        this.contentType = contentType;
        return this;
    }

    public Schema getSchema() {
        return schema;
    }

    public Response setSchema(Schema schema) {
        this.schema = schema;
        return this;
    }

    @Override
    public boolean equals(Object o) {
        if (this == o) {
            return true;
        }
        if (!(o instanceof Response)) {
            return false;
        }
        Response other = (Response) o;
        return status == other.status
                && Objects.equals(contentType, other.contentType)
                && Objects.equals(schema, other.schema);
    }

    @Override
    public int hashCode() {
        return Objects.hash(status, contentType, schema);
    }

    @Override
    public String toString() {
        return "Response{" +
                "status=" + status +
                ", contentType=" + contentType +
                ", schema=" + schema +
                "}";
    }
}
