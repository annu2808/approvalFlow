package com.demo.demo.mapper;

import com.demo.demo.dto.user.UserSaveRequest;
import com.demo.demo.dto.user.UserSaveResponse;
import com.demo.demo.entity.User;
import org.springframework.stereotype.Component;

@Component
public class UserMapper {

    public User toEntity(UserSaveRequest dto) {
        User user = new User(dto.getName(), dto.getEmail());
        user.setProfile(dto.getProfile());
        return user;
    }

    public UserSaveResponse toDTO(User user) {
        UserSaveResponse dto = new UserSaveResponse();
        dto.setId(user.getId());
        dto.setName(user.getName());
        dto.setEmail(user.getEmail());
        dto.setProfile(user.getProfile());
        return dto;
    }
}