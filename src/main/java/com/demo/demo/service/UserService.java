package com.demo.demo.service;

import com.demo.demo.dto.user.UserSaveRequest;
import com.demo.demo.dto.user.UserSaveResponse;

import java.util.List;

public interface UserService {

    UserSaveResponse create(UserSaveRequest dto);

    List<UserSaveResponse> getAll();

    UserSaveResponse update(UserSaveRequest dto);

    void delete(Long id);
}