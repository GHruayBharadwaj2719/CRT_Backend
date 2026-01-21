package CRT.dto;

public class CodeResponse {
    private String output;
    private String error;
    private boolean success;
    private long executionTime;

    public CodeResponse() {}

    public CodeResponse(String output, String error, boolean success, long executionTime) {
        this.output = output;
        this.error = error;
        this.success = success;
        this.executionTime = executionTime;
    }

    public String getOutput() {
        return output;
    }

    public void setOutput(String output) {
        this.output = output;
    }

    public String getError() {
        return error;
    }

    public void setError(String error) {
        this.error = error;
    }

    public boolean isSuccess() {
        return success;
    }

    public void setSuccess(boolean success) {
        this.success = success;
    }

    public long getExecutionTime() {
        return executionTime;
    }

    public void setExecutionTime(long executionTime) {
        this.executionTime = executionTime;
    }
}
