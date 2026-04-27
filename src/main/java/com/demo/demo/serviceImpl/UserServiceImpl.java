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

@Service

public class UserServiceImpl implements UserService {

    @Autowired
    private UserRepository repo;

    @Autowired
    private UserMapper userMapper;

    @Override
    @RequiresApproval
    @Transactional
    public UserSaveResponse create(final UserSaveRequest dto) {
        final User user = userMapper.toEntity(dto);
        return userMapper.toDTO(repo.save(user));
    }

    @Override
    @Transactional(readOnly = true)
    public List<UserSaveResponse> getAll() {
        return repo.findAll()
                .stream()
                .map(userMapper::toDTO)
                .collect(Collectors.toList());
    }
}