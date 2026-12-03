package vysh;

import java.util.List;
import java.util.UUID;

public final class Api {
    private Api() {}

    public record Submission(UUID id, String student, String assignmentId, String filename, String submittedAt) {}
    public record Artifact(Submission submission, byte[] content) {}
    public record Report(Submission submission, String status, boolean success, String details) {}
    public record Summary(int total, int passed, int failed, List<Report> reports) {}
}
