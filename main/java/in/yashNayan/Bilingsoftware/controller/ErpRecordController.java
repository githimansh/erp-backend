package in.yashNayan.Bilingsoftware.controller;

import in.yashNayan.Bilingsoftware.service.ErpRecordService;
import in.yashNayan.Bilingsoftware.dto.request.Mutation;
import in.yashNayan.Bilingsoftware.dto.request.Mutation;
import java.util.*;
import lombok.RequiredArgsConstructor;
import org.springframework.http.HttpStatus;
import org.springframework.web.bind.annotation.*;

@RestController
@RequestMapping("/api/erp")
@RequiredArgsConstructor
public class ErpRecordController {
    private final ErpRecordService service;

    @GetMapping("/{module}")
    public List<Map<String,Object>> list(@PathVariable String module) {
        return service.list(module);
    }

    @PostMapping("/{module}")
    public Map<String,Object> mutate(@PathVariable String module, @RequestBody Mutation request) {
        return service.mutate(module, request);
    }

}
