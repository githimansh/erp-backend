package in.yashNayan.Bilingsoftware.security;

public interface AdminAccessService {
    void requirePlatformAdmin();
    String currentUsername();
}
