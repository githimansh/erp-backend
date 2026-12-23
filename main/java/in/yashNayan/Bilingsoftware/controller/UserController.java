package in.yashNayan.Bilingsoftware.controller;

import in.yashNayan.Bilingsoftware.dto.UserRequest;
import in.yashNayan.Bilingsoftware.dto.UserResponse;
import in.yashNayan.Bilingsoftware.service.UserService;
import lombok.RequiredArgsConstructor;
import org.springframework.http.HttpStatus;
import org.springframework.web.bind.annotation.*;
import java.util.List;

@RestController @RequiredArgsConstructor @RequestMapping("/admin")
public class UserController {
    private final UserService userService;
    @PostMapping("/register") @ResponseStatus(HttpStatus.CREATED)
    public UserResponse registerUser(@RequestBody UserRequest request) { return userService.createUser(request); }
    @GetMapping("/users") public List<UserResponse> readUsers() { return userService.readUsers(); }
    @PostMapping("/users/delete/{id}") @ResponseStatus(HttpStatus.NO_CONTENT)
    public void deleteUser(@PathVariable String id) { userService.deleteUser(id); }
}
