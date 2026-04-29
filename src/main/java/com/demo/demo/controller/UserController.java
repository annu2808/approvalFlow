package com.demo.demo.controller;

import com.demo.demo.dto.user.UserSaveRequest;
import com.demo.demo.dto.user.UserSaveResponse;
import com.demo.demo.service.UserService;
import jakarta.validation.Valid;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.web.bind.annotation.*;

import java.util.List;

@RestController
@RequestMapping("/api/users")
public class UserController {

    @Autowired
    private UserService service;

    @PostMapping
    public UserSaveResponse create(@Valid @RequestBody UserSaveRequest dto) {

        return service.create(dto);
    }

    @GetMapping
    public List<UserSaveResponse> getAll() {
        return service.getAll();
    }

    @PutMapping("/{id}")
    public UserSaveResponse update(@PathVariable Long id,
                                   @Valid @RequestBody UserSaveRequest request) {
        request.setId(id);
        return service.update(request);
    }

    @DeleteMapping("/{id}")
    public String delete(@PathVariable Long id) {
        service.delete(id);
        return "User deleted successfully";
    }
}

