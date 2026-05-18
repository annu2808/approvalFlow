package com.demo.demo.dto.user;

import com.demo.demo.dto.Response;
import com.demo.demo.entity.Profile;
import lombok.Data;

@Data
public class UserSaveResponse extends Response {
    private static final long serialVersionUID = 1L;

    private Long id;
    private String name;
    private String email;
    private Profile profile;
}