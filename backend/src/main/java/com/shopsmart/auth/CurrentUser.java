package com.shopsmart.auth;

import com.shopsmart.user.Role;

public record CurrentUser(Long id, String email, String name, Role role) {
    public boolean isStaff() {
        return role != Role.CUSTOMER;
    }
}
