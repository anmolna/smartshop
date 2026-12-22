package com.shopsmart.user;

import com.shopsmart.audit.AuditService;
import com.shopsmart.auth.CurrentUser;
import jakarta.validation.Valid;
import jakarta.validation.constraints.NotNull;
import java.util.List;
import org.springframework.http.HttpStatus;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.web.bind.annotation.*;
import org.springframework.web.server.ResponseStatusException;

@RestController
@RequestMapping("/api/users")
@PreAuthorize("hasRole('ADMIN')")
public class UserController {
    public record UserView(Long id, String email, String name, Role role) {}
    public record RoleUpdate(@NotNull Role role) {}

    private final UserRepository users;

    private final AuditService audit;

    public UserController(UserRepository users, AuditService audit) {
        this.audit = audit;
        this.users = users;
    }

    @GetMapping
    List<UserView> list() {
        return users.findAll().stream().map(UserController::view).toList();
    }

    @PatchMapping("/{id}/role")
    UserView changeRole(@PathVariable Long id, @Valid @RequestBody RoleUpdate body,
                        @AuthenticationPrincipal CurrentUser me) {
        if (me.id().equals(id)) {
            throw new ResponseStatusException(HttpStatus.BAD_REQUEST, "You cannot change your own role");
        }
        User user = users.findById(id)
                .orElseThrow(() -> new ResponseStatusException(HttpStatus.NOT_FOUND));
        user.setRole(body.role());
        User saved = users.save(user);
        audit.record(me.id(), "ROLE_" + body.role(), "user:" + id);
        return view(saved);
    }

    private static UserView view(User u) {
        return new UserView(u.getId(), u.getEmail(), u.getName(), u.getRole());
    }
}
