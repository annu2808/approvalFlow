package com.demo.demo.serviceImpl;

import com.demo.demo.annotation.RequiresApproval;
import com.demo.demo.dto.user.UserSaveRequest;
import com.demo.demo.dto.user.UserSaveResponse;
import com.demo.demo.entity.User;
import com.demo.demo.mapper.UserMapper;
import com.demo.demo.repository.UserRepository;
import com.demo.demo.service.UserService;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.util.List;
import java.util.stream.Collectors;

/**
 * User service with create, read, update, delete operations.
 * Create, update, delete operations are tracked for approval workflow.
 */
@Service
public class UserServiceImpl implements UserService {

    @Autowired
    private UserRepository repo;

    @Autowired
    private UserMapper userMapper;

    /**
     * Create new user. Tracked for approval via @RequiresApproval.
     */
    @Override
    @RequiresApproval
    @Transactional
    public UserSaveResponse create(final UserSaveRequest dto) {
        final User user = userMapper.toEntity(dto);
        return userMapper.toDTO(repo.save(user));
    }

    /**
     * Retrieve all users.
     */
    @Override
    @Transactional(readOnly = true)
    public List<UserSaveResponse> getAll() {
        return repo.findAll()
                .stream()
                .map(userMapper::toDTO)
                .collect(Collectors.toList());
    }

    /**
     * Update user. Validates ID exists and email is unique.
     * Tracked for approval via @RequiresApproval.
     */
    @Override
    @RequiresApproval
    @Transactional
    public UserSaveResponse update(final UserSaveRequest dto) {
        if (dto.getId() == null) {
            throw new IllegalArgumentException("User id is required");
        }

        final User user = repo.findById(dto.getId())
                .orElseThrow(() -> new RuntimeException("User not found"));

        // Ensure email uniqueness
        if (repo.countByEmailIgnoreCaseAndIdNot(dto.getEmail(), dto.getId()) > 0) {
            throw new RuntimeException("Another user with same email already exists");
        }

        user.setName(dto.getName());
        user.setEmail(dto.getEmail());
        user.setProfile(dto.getProfile());
        return userMapper.toDTO(repo.save(user));
    }

    /**
     * Delete user by ID. Tracked for approval via @RequiresApproval.
     */
    @Override
    @RequiresApproval
    @Transactional
    public void delete(final Long id) {
        final User user = repo.findById(id)
                .orElseThrow(() -> new RuntimeException("User not found"));
        repo.delete(user);
    }
}