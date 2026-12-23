package in.yashNayan.Bilingsoftware.service;

import in.yashNayan.Bilingsoftware.dto.request.Mutation;
import java.util.*;
import org.springframework.http.HttpStatus;
import org.springframework.web.server.ResponseStatusException;

public interface ErpRecordService {
    List<Map<String,Object>> list(String module);
    Map<String,Object> mutate(String module, Mutation request);
}
