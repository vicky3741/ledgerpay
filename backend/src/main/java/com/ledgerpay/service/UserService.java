package com.ledgerpay.service;

import com.ledgerpay.dto.PageResponse;
import com.ledgerpay.dto.UserResponse;
import com.ledgerpay.exception.ResourceNotFoundException;
import com.ledgerpay.repository.UserRepository;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.PageRequest;
import org.springframework.data.domain.Sort;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

@Service
public class UserService {

    private static final int MAX_PAGE_SIZE = 100;

    private final UserRepository userRepository;

    public UserService(UserRepository userRepository) {
        this.userRepository = userRepository;
    }

    @Transactional(readOnly = true)
    public UserResponse getById(Long id) {
        return userRepository.findById(id)
                .map(UserResponse::from)                  // User -> UserResponse
                .orElseThrow(() -> new ResourceNotFoundException("User " + id + " not found"));
    }

    @Transactional(readOnly = true)
    public PageResponse<UserResponse> listUsers(int page, int size) {
        int safePage = Math.max(page, 0);                                  // no negative pages
        int safeSize = Math.min(Math.max(size, 1), MAX_PAGE_SIZE);         // 1..100
        Page<UserResponse> result = userRepository
                .findAll(PageRequest.of(safePage, safeSize, Sort.by("id")))   // LIMIT/OFFSET in SQL
                .map(UserResponse::from);
        return PageResponse.from(result);
    }
}
