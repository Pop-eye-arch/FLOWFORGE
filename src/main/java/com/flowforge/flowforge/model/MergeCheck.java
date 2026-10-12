
package com.flowforge.flowforge.model;

import jakarta.persistence.*;
import java.time.LocalDateTime;

@Entity
@Table(name = "merge_checks")
public class MergeCheck {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long mergeCheckId;

    @ManyToOne(fetch = FetchType.LAZY)
    @JoinColumn(name = "pull_request_id", nullable = false)
    private PullRequest pullRequest;

    @Enumerated(EnumType.STRING)
    @Column(nullable = false)
    private CheckResult result;

    @Column(columnDefinition = "TEXT")
    private String details;

    @Column(nullable = false, updatable = false)
    private LocalDateTime checkedAt;

    public MergeCheck() {
    }

    public MergeCheck(PullRequest pullRequest, CheckResult result,
                      String details) {
        this.pullRequest = pullRequest;
        this.result = result;
        this.details = details;
    }

    @PrePersist
    protected void onCreate() {
        checkedAt = LocalDateTime.now();
    }

    public Long getMergeCheckId() {
        return mergeCheckId;
    }

    public PullRequest getPullRequest() {
        return pullRequest;
    }

    public void setPullRequest(PullRequest pullRequest) {
        this.pullRequest = pullRequest;
    }

    public CheckResult getResult() {
        return result;
    }

    public void setResult(CheckResult result) {
        this.result = result;
    }

    public String getDetails() {
        return details;
    }

    public void setDetails(String details) {
        this.details = details;
    }

    public LocalDateTime getCheckedAt() {
        return checkedAt;
    }
}

