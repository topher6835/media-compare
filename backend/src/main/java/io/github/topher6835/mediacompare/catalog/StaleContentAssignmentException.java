package io.github.topher6835.mediacompare.catalog;

public class StaleContentAssignmentException extends RuntimeException {

    private final long fileEntryId;

    public StaleContentAssignmentException(long fileEntryId) {
        super("FileEntry " + fileEntryId + " changed before ContentRecord publication");
        this.fileEntryId = fileEntryId;
    }

    public long fileEntryId() {
        return fileEntryId;
    }
}
