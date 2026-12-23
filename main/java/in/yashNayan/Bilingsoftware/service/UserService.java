package in.yashNayan.Bilingsoftware.service;

import in.yashNayan.Bilingsoftware.dto.UserRequest;
import in.yashNayan.Bilingsoftware.dto.UserResponse;

import java.util.List;

public interface UserService {

    UserResponse createUser(UserRequest request);

    String getUserRole(String email);

    List<UserResponse> readUsers();

    void deleteUser(String id);
}
