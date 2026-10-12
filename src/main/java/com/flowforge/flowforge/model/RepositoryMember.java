
package com.flowforge.flowforge.model;

import jakarta.persistence.*;

@Entity
@Table(
        name = "repository_members",
        uniqueConstraints = {
                @UniqueConstraint(
                        columnNames = {"user_id", "repo_id"}
                )
        }
)
public class RepositoryMember {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    @ManyToOne(fetch = FetchType.LAZY)
    @JoinColumn(name = "user_id", nullable = false)
    private User user;

    @ManyToOne(fetch = FetchType.LAZY)
    @JoinColumn(name = "repo_id", nullable = false)
    private Repo repo;


    @Enumerated(EnumType.STRING)
    @Column(nullable = false)
    private RepositoryRole role;

     public RepositoryMember() {
    }
    public RepositoryMember(User user, Repo repo, RepositoryRole role) {
         this.user = user;
         this.repo = repo;
         this.role = role;
     }

     public Long getId() {
         return id;
     }

     public User getUser() {
         return user;
     }

     public Repo getRepo() {
         return repo;
     }

     public void setUser(User user) {
        this.user = user;
    }

    public void setRepo(Repo repo) {
        this.repo = repo;
    }

    public RepositoryRole getRole() {
        return role;
    }

    public void setRole(RepositoryRole role) {
        this.role = role;
    }



}
