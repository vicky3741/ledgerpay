package com.ledgerpay.repository;

import com.ledgerpay.entity.User;
import org.springframework.data.jpa.repository.JpaRepository;

import java.util.Optional;

public interface UserRepository extends JpaRepository<User, Long> {

    Optional<User> findByEmail(String email);   // for login

    boolean existsByEmail(String email);        // for register (duplicate check)

    boolean existsByUpiId(String upiId);        // to make UPI IDs unique
}