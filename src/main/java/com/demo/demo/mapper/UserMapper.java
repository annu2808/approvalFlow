package com.demo.demo.mapper;

import com.demo.demo.dto.user.UserSaveRequest;
import com.demo.demo.dto.user.UserSaveResponse;
import com.demo.demo.entity.User;
import org.springframework.stereotype.Component;

@Component
public class UserMapper {

    public User toEntity(UserSaveRequest dto) {
        return new User(dto.getName(), dto.getEmail());
    }

    public UserSaveResponse toDTO(User user) {
        UserSaveResponse dto = new UserSaveResponse();
        dto.setId(user.getId());
        dto.setName(user.getName());
        dto.setEmail(user.getEmail());
        return dto;
    }
}