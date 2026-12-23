package in.yashNayan.Bilingsoftware.controller;

import com.fasterxml.jackson.core.JsonProcessingException;
import com.fasterxml.jackson.databind.ObjectMapper;
import in.yashNayan.Bilingsoftware.dto.CategoryRequest;
import in.yashNayan.Bilingsoftware.dto.CategoryResponse;
import in.yashNayan.Bilingsoftware.service.CategoryService;
import lombok.RequiredArgsConstructor;
import org.springframework.http.HttpStatus;
import org.springframework.web.bind.annotation.*;
import org.springframework.web.multipart.MultipartFile;
import java.util.List;

@RestController
@RequiredArgsConstructor
public class CategoryController {
    private final CategoryService categoryService;
    private final ObjectMapper objectMapper;
    @PostMapping("/admin/categories") @ResponseStatus(HttpStatus.CREATED)
    public CategoryResponse addCategory(@RequestPart("category") String categoryString, @RequestPart("file") MultipartFile file) throws JsonProcessingException {
        return categoryService.add(objectMapper.readValue(categoryString, CategoryRequest.class), file);
    }
    @GetMapping("/categories") public List<CategoryResponse> fetchCategories() { return categoryService.read(); }
    @ResponseStatus(HttpStatus.NO_CONTENT) @PostMapping("/admin/categories/delete/{categoryId}")
    public void remove(@PathVariable String categoryId) { categoryService.delete(categoryId); }
}
