package in.yashNayan.Bilingsoftware.service;

import in.yashNayan.Bilingsoftware.dto.CategoryRequest;
import in.yashNayan.Bilingsoftware.dto.CategoryResponse;
import org.springframework.web.multipart.MultipartFile;

import java.util.List;

public interface CategoryService {

    CategoryResponse add(CategoryRequest request, MultipartFile file);

    List<CategoryResponse> read();

    void delete(String categoryId);
}
