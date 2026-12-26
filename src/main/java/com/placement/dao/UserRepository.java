package com.placement.dao;

import com.placement.model.AppUser;

import java.util.Optional;

public interface UserRepository {

    void create(String fullName, String email, String passwordHash, String role);

    Optional<AppUser> findByEmail(String email);
}
