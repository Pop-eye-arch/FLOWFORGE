package com.flowforge.flowforge;

import com.flowforge.flowforge.model.*;
import com.flowforge.flowforge.service.*;
import jakarta.servlet.http.HttpServletRequest;
import jakarta.servlet.http.HttpSession;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.stereotype.Controller;
import org.springframework.ui.Model;
import org.springframework.web.bind.annotation.*;
import org.springframework.web.servlet.mvc.support.RedirectAttributes;

import java.util.Collections;
import java.util.HashMap;
import java.util.HashSet;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.Set;

@Controller
public class HomeController {

    @Autowired(required = false)
    private UserService userService;

    @Autowired(required = false)
    private RepoService repoService;

    @Autowired(required = false)
    private BranchService branchService;

    @Autowired(required = false)
    private PullRequestService pullRequestService;

    @Autowired(required = false)
    private ActivityLogService activityLogService;

    @Autowired(required = false)
    private NotificationService notificationService;

    public HomeController() {
    }

    public HomeController(UserService userService,
                          RepoService repoService,
                          BranchService branchService,
                          PullRequestService pullRequestService,
                          ActivityLogService activityLogService,
                          NotificationService notificationService) {
        this.userService = userService;
        this.repoService = repoService;
        this.branchService = branchService;
        this.pullRequestService = pullRequestService;
        this.activityLogService = activityLogService;
        this.notificationService = notificationService;
    }

    private User getCurrentUser(HttpSession session) {
        if (session == null) return null;
        return (User) session.getAttribute("user");
    }

    // ----------------------------------------------------
    // Landing & Authentication
    // ----------------------------------------------------

    // Landing page
    @GetMapping({"/", "/home"})
    public String home() {
        return "home";
    }

    // Show login page (redirect to dashboard if already logged in)
    @GetMapping("/login")
    public String login(HttpSession session) {
        if (session != null && session.getAttribute("user") != null) {
            return "redirect:/dashboard";
        }
        return "Log-In";
    }

    // Process login form submission
    @PostMapping("/login")
    public String handleLogin(@RequestParam(required = false) String username,
                              @RequestParam(required = false) String password,
                              HttpSession session,
                              RedirectAttributes ra) {
        if (userService == null) {
            return "redirect:/login?error=true";
        }

        // Verify username and BCrypt password hash
        Optional<User> authUser = userService.authenticate(username, password);
        if (authUser.isEmpty()) {
            ra.addAttribute("error", "true");
            return "redirect:/login";
        }

        // Store authenticated user in HTTP session
        User user = authUser.get();
        session.setAttribute("user", user);

        // Record successful login in activity log
        if (activityLogService != null) {
            activityLogService.log(user, null, "USER_LOGIN", "User @" + user.getUsername() + " logged in.");
        }

        return "redirect:/dashboard";
    }

    // Show registration page
    @GetMapping("/register")
    public String registerPage(HttpSession session) {
        if (session != null && session.getAttribute("user") != null) {
            return "redirect:/dashboard";
        }
        return "register";
    }

    // Process new user registration
    @PostMapping("/register")
    public String handleRegister(@RequestParam(required = false) String username,
                                 @RequestParam(required = false) String email,
                                 @RequestParam(required = false) String password,
                                 @RequestParam(required = false) String confirmPassword,
                                 RedirectAttributes ra) {
        if (userService == null) {
            ra.addFlashAttribute("errorMessage", "Service unavailable.");
            return "redirect:/register";
        }

        // Check that the two password fields match
        if (password == null || !password.equals(confirmPassword)) {
            ra.addFlashAttribute("errorMessage", "Passwords do not match.");
            return "redirect:/register";
        }

        try {
            // Hash password and save new DEVELOPER user
            userService.registerUser(username, email, password);
            ra.addAttribute("registered", "true");
            return "redirect:/login";
        } catch (Exception e) {
            // Display error (e.g. username/email already taken)
            ra.addFlashAttribute("errorMessage", e.getMessage());
            return "redirect:/register";
        }
    }

    @GetMapping("/logout")
    public String logoutGet(HttpSession session) {
        if (session != null) {
            session.invalidate();
        }
        return "redirect:/login?logout=true";
    }

    @PostMapping("/logout")
    public String logoutPost(HttpSession session) {
        if (session != null) {
            session.invalidate();
        }
        return "redirect:/login?logout=true";
    }

    // ----------------------------------------------------
    // Dashboard
    // ----------------------------------------------------

    // Loads summary stats, accessible repos, recent activity, and notifications for the dashboard
    @GetMapping("/dashboard")
    public String dashboard(Model model, HttpSession session) {
        User user = getCurrentUser(session);
        if (user != null && repoService != null) {
            // Fetch repos accessible to this user (Team Leads see all, devs see their own)
            List<Repo> userRepos = repoService.getAccessibleRepos(user);
            List<PullRequest> allPrs = pullRequestService != null ? pullRequestService.getAllPullRequests() : Collections.emptyList();
            long openPrCount = pullRequestService != null ? pullRequestService.countByStatus(PullRequestStatus.OPEN) : 0;
            long unreadNotifications = notificationService != null ? notificationService.getUnreadCount(user) : 0;
            List<Notification> notifications = notificationService != null ? notificationService.getUserNotifications(user) : Collections.emptyList();
            List<ActivityLog> activities = activityLogService != null ? activityLogService.getRecentActivities() : Collections.emptyList();

            // Count total branches across all accessible repositories
            int totalBranches = userRepos.stream()
                    .mapToInt(r -> (r.getBranches() != null) ? r.getBranches().size() : 0)
                    .sum();

            // Pass data to the Thymeleaf template
            model.addAttribute("currentUser", user);
            model.addAttribute("repos", userRepos);
            model.addAttribute("repoCount", userRepos.size());
            model.addAttribute("branchCount", totalBranches);
            model.addAttribute("openPrCount", openPrCount);
            model.addAttribute("unreadCount", unreadNotifications);
            model.addAttribute("notifications", notifications);
            model.addAttribute("activities", activities);
            model.addAttribute("recentPRs", allPrs.stream().limit(5).toList());
        }
        return "Repo-Dashboard";
    }

    // ----------------------------------------------------
    // Repository Management
    // ----------------------------------------------------

    // Shows repositories and their collaborators
    @GetMapping("/repos")
    public String repos(Model model, HttpSession session) {
        User user = getCurrentUser(session);
        if (user != null && repoService != null) {
            List<Repo> repos = repoService.getAccessibleRepos(user);
            List<User> allUsers = userService != null ? userService.findAllUsers() : Collections.emptyList();

            // Map each repo to its member list so the template can show collaborators
            Map<Long, List<RepositoryMember>> repoMembers = new HashMap<>();
            Map<Long, List<User>> eligibleUsers = new HashMap<>();
            for (Repo r : repos) {
                List<RepositoryMember> members = repoService.getMembers(r);
                repoMembers.put(r.getRepoId(), members != null ? members : Collections.emptyList());

                Set<Long> excludedUserIds = new HashSet<>();
                if (r.getOwner() != null && r.getOwner().getId() != null) {
                    excludedUserIds.add(r.getOwner().getId());
                }
                if (members != null) {
                    for (RepositoryMember m : members) {
                        if (m.getUser() != null && m.getUser().getId() != null) {
                            excludedUserIds.add(m.getUser().getId());
                        }
                    }
                }
                List<User> eligible = allUsers.stream()
                        .filter(u -> u.getId() != null && !excludedUserIds.contains(u.getId()))
                        .toList();
                eligibleUsers.put(r.getRepoId(), eligible);
            }

            model.addAttribute("currentUser", user);
            model.addAttribute("repos", repos);
            model.addAttribute("allUsers", allUsers);
            model.addAttribute("repoMembers", repoMembers);
            model.addAttribute("eligibleUsers", eligibleUsers);
        }
        return "Repo-Management";
    }

    @PostMapping("/repos/create")
    public String createRepo(@RequestParam String repoName,
                             @RequestParam(required = false) String repoDescription,
                             @RequestParam String repoUrl,
                             @RequestParam(defaultValue = "main") String defaultBranch,
                             HttpSession session,
                             RedirectAttributes ra) {
        User user = getCurrentUser(session);
        if (user == null) return "redirect:/login";

        try {
            repoService.createRepo(repoName, repoDescription, repoUrl, defaultBranch, user);
            ra.addFlashAttribute("successMessage", "Repository '" + repoName + "' created successfully.");
        } catch (Exception e) {
            ra.addFlashAttribute("errorMessage", e.getMessage());
        }
        return "redirect:/repos";
    }

    @PostMapping("/repos/{id}/archive")
    public String archiveRepo(@PathVariable Long id, HttpSession session, RedirectAttributes ra) {
        User user = getCurrentUser(session);
        if (user == null) return "redirect:/login";

        try {
            repoService.archiveRepo(id, user);
            ra.addFlashAttribute("successMessage", "Repository archived.");
        } catch (Exception e) {
            ra.addFlashAttribute("errorMessage", e.getMessage());
        }
        return "redirect:/repos";
    }

    @PostMapping("/repos/{id}/unarchive")
    public String unarchiveRepo(@PathVariable Long id, HttpSession session, RedirectAttributes ra) {
        User user = getCurrentUser(session);
        if (user == null) return "redirect:/login";

        try {
            repoService.unarchiveRepo(id, user);
            ra.addFlashAttribute("successMessage", "Repository unarchived.");
        } catch (Exception e) {
            ra.addFlashAttribute("errorMessage", e.getMessage());
        }
        return "redirect:/repos";
    }

    @PostMapping("/repos/{id}/members/add")
    public String addRepoMember(@PathVariable Long id,
                                @RequestParam String username,
                                @RequestParam(required = false) RepositoryRole role,
                                HttpSession session,
                                RedirectAttributes ra) {
        User user = getCurrentUser(session);
        if (user == null) return "redirect:/login";

        try {
            RepositoryRole assignedRole = role != null ? role : RepositoryRole.CONTRIBUTOR;
            repoService.addMember(id, username, assignedRole, user);
            ra.addFlashAttribute("successMessage", "User @" + username.trim() + " added as " + assignedRole + ".");
        } catch (Exception e) {
            ra.addFlashAttribute("errorMessage", e.getMessage());
        }
        return "redirect:/repos";
    }

    @PostMapping("/repos/{id}/members/{memberId}/role")
    public String updateRepoMemberRole(@PathVariable Long id,
                                       @PathVariable Long memberId,
                                       @RequestParam(required = false) RepositoryRole role,
                                       HttpSession session,
                                       RedirectAttributes ra) {
        User user = getCurrentUser(session);
        if (user == null) return "redirect:/login";

        try {
            repoService.updateMemberRole(id, memberId, role, user);
            ra.addFlashAttribute("successMessage", "Member role updated to " + role + ".");
        } catch (Exception e) {
            ra.addFlashAttribute("errorMessage", e.getMessage());
        }
        return "redirect:/repos";
    }

    @PostMapping("/repos/{id}/members/{memberId}/remove")
    public String removeRepoMember(@PathVariable Long id,
                                   @PathVariable Long memberId,
                                   HttpSession session,
                                   RedirectAttributes ra) {
        User user = getCurrentUser(session);
        if (user == null) return "redirect:/login";

        try {
            repoService.removeMember(id, memberId, user);
            ra.addFlashAttribute("successMessage", "Collaborator removed from repository.");
        } catch (Exception e) {
            ra.addFlashAttribute("errorMessage", e.getMessage());
        }
        return "redirect:/repos";
    }

    // ----------------------------------------------------
    // Branch Management
    // ----------------------------------------------------

    @GetMapping("/branches")
    public String branches(@RequestParam(required = false) Long repoId,
                           Model model,
                           HttpSession session) {
        User user = getCurrentUser(session);
        if (user != null && repoService != null) {
            List<Repo> repos = repoService.getAccessibleRepos(user);
            Repo selectedRepo = null;

            if (repoId != null) {
                selectedRepo = repos.stream()
                        .filter(r -> r.getRepoId().equals(repoId))
                        .findFirst()
                        .orElse(null);
            }
            if (selectedRepo == null && !repos.isEmpty()) {
                selectedRepo = repos.get(0);
            }

            List<Branch> branches = Collections.emptyList();
            if (selectedRepo != null && branchService != null) {
                branches = branchService.getBranchesByRepo(selectedRepo);
            }

            model.addAttribute("currentUser", user);
            model.addAttribute("repos", repos);
            model.addAttribute("selectedRepo", selectedRepo);
            model.addAttribute("branches", branches);
        }
        return "Branch-Management";
    }

    @PostMapping("/branches/create")
    public String createBranch(@RequestParam Long repoId,
                               @RequestParam String branchName,
                               @RequestParam(defaultValue = "ACTIVE") BranchStatus status,
                               HttpSession session,
                               RedirectAttributes ra) {
        User user = getCurrentUser(session);
        if (user == null) return "redirect:/login";

        try {
            branchService.createBranch(repoId, branchName, status, user);
            ra.addFlashAttribute("successMessage", "Branch '" + branchName + "' created.");
        } catch (Exception e) {
            ra.addFlashAttribute("errorMessage", e.getMessage());
        }
        return "redirect:/branches?repoId=" + repoId;
    }

    @PostMapping("/branches/{id}/toggle-protect")
    public String toggleBranchProtection(@PathVariable Long id,
                                         @RequestParam(required = false) Long repoId,
                                         HttpSession session,
                                         RedirectAttributes ra) {
        User user = getCurrentUser(session);
        if (user == null) return "redirect:/login";

        try {
            Branch branch = branchService.toggleProtection(id, user);
            ra.addFlashAttribute("successMessage", "Branch '" + branch.getBranchName() + "' protection updated to " + branch.getStatus());
            if (repoId == null) {
                repoId = branch.getRepo().getRepoId();
            }
        } catch (Exception e) {
            ra.addFlashAttribute("errorMessage", e.getMessage());
        }
        return (repoId != null) ? "redirect:/branches?repoId=" + repoId : "redirect:/branches";
    }

    // ----------------------------------------------------
    // Pull Requests & Merge Support
    // ----------------------------------------------------

    @GetMapping("/pulls")
    public String pulls(@RequestParam(required = false) Long repoId,
                        @RequestParam(required = false) Long prId,
                        Model model,
                        HttpSession session) {
        User user = getCurrentUser(session);
        if (user != null && repoService != null) {
            List<Repo> repos = repoService.getAccessibleRepos(user);
            Repo selectedRepo = null;

            if (repoId != null) {
                selectedRepo = repos.stream()
                        .filter(r -> r.getRepoId().equals(repoId))
                        .findFirst()
                        .orElse(null);
            }

            List<PullRequest> prs;
            if (pullRequestService != null) {
                if (selectedRepo != null) {
                    prs = pullRequestService.getPullRequestsByRepo(selectedRepo);
                } else {
                    prs = pullRequestService.getAllPullRequests();
                }
            } else {
                prs = Collections.emptyList();
            }

            PullRequest selectedPr = null;
            List<MergeCheck> checks = Collections.emptyList();
            if (prId != null && pullRequestService != null) {
                try {
                    selectedPr = pullRequestService.getPullRequestById(prId);
                    checks = pullRequestService.getChecksForPullRequest(selectedPr);
                } catch (Exception ignored) {}
            } else if (!prs.isEmpty() && pullRequestService != null) {
                selectedPr = prs.get(0);
                checks = pullRequestService.getChecksForPullRequest(selectedPr);
            }

            List<Branch> branches = Collections.emptyList();
            if (selectedRepo != null && branchService != null) {
                branches = branchService.getBranchesByRepo(selectedRepo);
            } else if (!repos.isEmpty() && branchService != null) {
                branches = branchService.getBranchesByRepo(repos.get(0));
            }

            model.addAttribute("currentUser", user);
            model.addAttribute("repos", repos);
            model.addAttribute("selectedRepo", selectedRepo);
            model.addAttribute("pullRequests", prs);
            model.addAttribute("selectedPr", selectedPr);
            model.addAttribute("checks", checks);
            model.addAttribute("branches", branches);
            if (selectedPr != null && repoService != null) {
                model.addAttribute("canManagePr", repoService.canManageRepo(selectedPr.getRepo(), user));
            } else {
                model.addAttribute("canManagePr", false);
            }
        }
        return "Pull-RequestAndMergeSupport";
    }

    @PostMapping("/pulls/create")
    public String createPullRequest(@RequestParam Long repoId,
                                    @RequestParam String title,
                                    @RequestParam(required = false) String description,
                                    @RequestParam Long sourceBranchId,
                                    @RequestParam Long targetBranchId,
                                    HttpSession session,
                                    RedirectAttributes ra) {
        User user = getCurrentUser(session);
        if (user == null) return "redirect:/login";

        try {
            PullRequest pr = pullRequestService.createPullRequest(repoId, title, description, sourceBranchId, targetBranchId, user);
            ra.addFlashAttribute("successMessage", "Pull request #" + pr.getPullRequestId() + " opened successfully.");
            return "redirect:/pulls?repoId=" + repoId + "&prId=" + pr.getPullRequestId();
        } catch (Exception e) {
            ra.addFlashAttribute("errorMessage", e.getMessage());
            return "redirect:/pulls?repoId=" + repoId;
        }
    }

    @PostMapping("/pulls/{id}/merge-checks")
    public String runMergeChecks(@PathVariable Long id,
                                 HttpSession session,
                                 RedirectAttributes ra) {
        User user = getCurrentUser(session);
        if (user == null) return "redirect:/login";

        try {
            PullRequest pr = pullRequestService.getPullRequestById(id);
            pullRequestService.runMergeChecks(pr);
            ra.addFlashAttribute("successMessage", "Merge checks completed.");
            return "redirect:/pulls?repoId=" + pr.getRepo().getRepoId() + "&prId=" + id;
        } catch (Exception e) {
            ra.addFlashAttribute("errorMessage", e.getMessage());
            return "redirect:/pulls?prId=" + id;
        }
    }

    @PostMapping("/pulls/{id}/approve")
    public String approvePullRequest(@PathVariable Long id,
                                     HttpSession session,
                                     RedirectAttributes ra) {
        User user = getCurrentUser(session);
        if (user == null) return "redirect:/login";

        try {
            PullRequest pr = pullRequestService.approvePullRequest(id, user);
            ra.addFlashAttribute("successMessage", "Pull request #" + pr.getPullRequestId() + " approved.");
            return "redirect:/pulls?repoId=" + pr.getRepo().getRepoId() + "&prId=" + id;
        } catch (Exception e) {
            ra.addFlashAttribute("errorMessage", e.getMessage());
            return "redirect:/pulls?prId=" + id;
        }
    }

    @PostMapping("/pulls/{id}/reject")
    public String rejectPullRequest(@PathVariable Long id,
                                    @RequestParam(required = false) String reason,
                                    HttpSession session,
                                    RedirectAttributes ra) {
        User user = getCurrentUser(session);
        if (user == null) return "redirect:/login";

        try {
            PullRequest pr = pullRequestService.rejectPullRequest(id, user, reason);
            ra.addFlashAttribute("successMessage", "Pull request #" + pr.getPullRequestId() + " rejected.");
            return "redirect:/pulls?repoId=" + pr.getRepo().getRepoId() + "&prId=" + id;
        } catch (Exception e) {
            ra.addFlashAttribute("errorMessage", e.getMessage());
            return "redirect:/pulls?prId=" + id;
        }
    }

    @PostMapping("/pulls/{id}/merge")
    public String mergePullRequest(@PathVariable Long id,
                                   HttpSession session,
                                   RedirectAttributes ra) {
        User user = getCurrentUser(session);
        if (user == null) return "redirect:/login";

        try {
            PullRequest pr = pullRequestService.mergePullRequest(id, user);
            ra.addFlashAttribute("successMessage", "Pull request #" + pr.getPullRequestId() + " merged successfully!");
            return "redirect:/pulls?repoId=" + pr.getRepo().getRepoId() + "&prId=" + id;
        } catch (Exception e) {
            ra.addFlashAttribute("errorMessage", e.getMessage());
            return "redirect:/pulls?prId=" + id;
        }
    }

    @PostMapping("/pulls/{id}/close")
    public String closePullRequest(@PathVariable Long id,
                                   HttpSession session,
                                   RedirectAttributes ra) {
        User user = getCurrentUser(session);
        if (user == null) return "redirect:/login";

        try {
            PullRequest pr = pullRequestService.closePullRequest(id, user);
            ra.addFlashAttribute("successMessage", "Pull request #" + pr.getPullRequestId() + " closed.");
            return "redirect:/pulls?repoId=" + pr.getRepo().getRepoId() + "&prId=" + id;
        } catch (Exception e) {
            ra.addFlashAttribute("errorMessage", e.getMessage());
            return "redirect:/pulls?prId=" + id;
        }
    }

    // ----------------------------------------------------
    // Notifications
    // ----------------------------------------------------

    @PostMapping("/notifications/{id}/read")
    public String markNotificationRead(@PathVariable Long id,
                                       HttpSession session,
                                       HttpServletRequest request) {
        User user = getCurrentUser(session);
        if (user != null && notificationService != null) {
            notificationService.markAsRead(id, user);
        }
        String referer = request.getHeader("Referer");
        return referer != null ? "redirect:" + referer : "redirect:/dashboard";
    }

    @PostMapping("/notifications/read-all")
    public String markAllNotificationsRead(HttpSession session,
                                           HttpServletRequest request) {
        User user = getCurrentUser(session);
        if (user != null && notificationService != null) {
            notificationService.markAllAsRead(user);
        }
        String referer = request.getHeader("Referer");
        return referer != null ? "redirect:" + referer : "redirect:/dashboard";
    }
}
