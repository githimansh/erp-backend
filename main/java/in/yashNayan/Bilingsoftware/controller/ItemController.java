package in.yashNayan.Bilingsoftware.controller;

import com.fasterxml.jackson.databind.ObjectMapper;
import in.yashNayan.Bilingsoftware.dto.ItemRequest;
import in.yashNayan.Bilingsoftware.dto.ItemResponse;
import in.yashNayan.Bilingsoftware.service.ItemService;
import lombok.RequiredArgsConstructor;
import org.springframework.http.HttpStatus;
import org.springframework.web.bind.annotation.*;
import org.springframework.web.multipart.MultipartFile;
import java.util.List;

@RestController
@RequiredArgsConstructor
public class ItemController {
    private final ItemService itemService;
    private final ObjectMapper objectMapper;
    @ResponseStatus(HttpStatus.CREATED)
    @PostMapping("/admin/items")
    public ItemResponse addItem(@RequestPart("item") String itemString, @RequestPart("file") MultipartFile file) throws com.fasterxml.jackson.core.JsonProcessingException {
        return itemService.add(objectMapper.readValue(itemString, ItemRequest.class), file);
    }
    @GetMapping("/items") public List<ItemResponse> readItems() { return itemService.fetchItems(); }
    @ResponseStatus(HttpStatus.NO_CONTENT)
    @PostMapping("/admin/items/delete/{itemId}")
    public void removeItem(@PathVariable String itemId) { itemService.deleteItem(itemId); }
}
