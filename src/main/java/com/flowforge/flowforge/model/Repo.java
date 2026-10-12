
package com.flowforge.flowforge.model;

import jakarta.persistence.*;
import java.time.LocalDateTime;
import java.util.*;


@Entity
@Table(name = "repos")
public class Repo {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long repoId;

    @Column(nullable = false)
    private String repoName;

    @Column(columnDefinition = "TEXT")
    private String repoDescription;

    @Column(nullable = false)
    private String repoUrl;

    private String defaultBranch;

    @Column(nullable = false)
    private boolean archived = false;

    private LocalDateTime createdAt;

    @ManyToOne(fetch = FetchType.LAZY)
    @JoinColumn(name = "owner_id", nullable = false)
    private User owner;

    @OneToMany(mappedBy = "repo", cascade = CascadeType.ALL)
    private List<Branch> branches = new ArrayList<>();


    public Repo() {
    }

    public Repo(String repoName, String repoDescription, String repoUrl,
                String defaultBranch, User owner) {
        this.repoName = repoName;
        this.repoDescription = repoDescription;
        this.repoUrl = repoUrl;
        this.defaultBranch = defaultBranch;
        this.owner = owner;
    }

    @PrePersist
    protected void onCreate() {
        createdAt = LocalDateTime.now();
    }

    public Long getRepoId() {
        return repoId;
    }

    public String getRepoName() {
        return repoName;
    }

    public void setRepoName(String repoName) {
        this.repoName = repoName;
    }

    public String getRepoDescription() {
        return repoDescription;
    }

    public void setRepoDescription(String repoDescription) {
        this.repoDescription = repoDescription;
    }

    public String getRepoUrl() {
        return repoUrl;
    }

    public void setRepoUrl(String repoUrl) {
        this.repoUrl = repoUrl;
    }

    public String getDefaultBranch() {
        return defaultBranch;
    }

    public void setDefaultBranch(String defaultBranch) {
        this.defaultBranch = defaultBranch;
    }

    public boolean isArchived() {
        return archived;
    }

    public void setArchived(boolean archived) {
        this.archived = archived;
    }

    public LocalDateTime getCreatedAt() {
        return createdAt;
    }

    public User getOwner() {
        return owner;
    }

    public void setOwner(User owner) {
        this.owner = owner;
    }

    public List<Branch> getBranches() {
        return branches;
    }
    public void setBranches(List<Branch> branches) {
        this.branches = branches;
    }

    public void addBranch(Branch branch) {
        branches.add(branch);
        branch.setRepo(this);
    }
}