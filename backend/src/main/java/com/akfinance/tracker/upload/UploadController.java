package com.akfinance.tracker.upload;

import com.akfinance.tracker.security.AccountPrincipal;
import com.akfinance.tracker.upload.UploadService.NewEntry;
import com.akfinance.tracker.upload.UploadService.Preview;
import java.io.IOException;
import java.util.List;
import org.springframework.http.HttpStatus;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.ResponseStatus;
import org.springframework.web.bind.annotation.RestController;
import org.springframework.web.multipart.MultipartFile;

@RestController
@RequestMapping("/api/statements")
public class UploadController {

    private final UploadService service;

    public UploadController(UploadService service) {
        this.service = service;
    }

    /** Reads the file and returns suggestions. Neither the file nor its password is kept. */
    @PostMapping("/read")
    public Preview read(@AuthenticationPrincipal AccountPrincipal user, @RequestParam MultipartFile file,
            @RequestParam(required = false) String password) throws IOException {
        return service.read(user.getId(), file.getBytes(), password);
    }

    @PostMapping("/save")
    @ResponseStatus(HttpStatus.CREATED)
    public void save(@AuthenticationPrincipal AccountPrincipal user, @RequestBody List<NewEntry> entries) {
        service.save(user.getId(), entries);
    }
}
