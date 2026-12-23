package in.yashNayan.Bilingsoftware.security.impl;

import in.yashNayan.Bilingsoftware.entity.UserRoleEntity;
import in.yashNayan.Bilingsoftware.repository.UserRoleRepository;
import in.yashNayan.Bilingsoftware.security.AdminAccessService;
import lombok.RequiredArgsConstructor;
import org.springframework.http.HttpStatus;
import org.springframework.security.core.Authentication;
import org.springframework.security.core.context.SecurityContextHolder;
import org.springframework.stereotype.Service;
import org.springframework.web.server.ResponseStatusException;

@Service
@RequiredArgsConstructor
public class AdminAccessServiceImpl implements AdminAccessService {

    private final UserRoleRepository userRoleRepository;

    @Override
    public void requirePlatformAdmin() {
        Authentication authentication = SecurityContextHolder.getContext().getAuthentication();
        if (authentication == null || !authentication.isAuthenticated()
                || "anonymousUser".equals(authentication.getName())) {
            throw new ResponseStatusException(HttpStatus.UNAUTHORIZED, "Authentication required");
        }
        boolean roleGranted = authentication.getAuthorities().stream()
                .anyMatch(authority -> "ROLE_ADMIN".equals(authority.getAuthority()));
        if (roleGranted) return;

        boolean databaseAdmin = userRoleRepository.findAllByUsernameAndActiveTrue(authentication.getName())
                .stream().anyMatch(role -> "ADMIN".equals(role.getRoleCode()));
        if (!databaseAdmin) {
            throw new ResponseStatusException(HttpStatus.FORBIDDEN, "Platform administrator access required");
        }
    }

    @Override
    public String currentUsername() {
        Authentication authentication = SecurityContextHolder.getContext().getAuthentication();
        return authentication == null ? "system" : authentication.getName();
    }
}
