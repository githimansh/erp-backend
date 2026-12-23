package in.yashNayan.Bilingsoftware.service;

import in.yashNayan.Bilingsoftware.dto.ItemRequest;
import in.yashNayan.Bilingsoftware.dto.ItemResponse;
import org.springframework.web.multipart.MultipartFile;

import java.util.List;

public interface ItemService {

    ItemResponse add(ItemRequest request, MultipartFile file);

    List<ItemResponse> fetchItems();

    void deleteItem(String itemId);
}
