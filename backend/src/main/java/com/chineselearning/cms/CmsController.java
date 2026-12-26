package com.chineselearning.cms;

import java.io.IOException;
import java.util.Map;
import java.util.UUID;
import org.springframework.http.CacheControl;
import org.springframework.http.HttpHeaders;
import org.springframework.http.HttpStatus;
import org.springframework.http.MediaType;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.DeleteMapping;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.PutMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RequestPart;
import org.springframework.web.bind.annotation.ResponseStatus;
import org.springframework.web.bind.annotation.RestController;
import org.springframework.web.multipart.MultipartFile;

@RestController
@RequestMapping("/api/v1/admin/cms")
class CmsController {
    private final CmsService service;

    CmsController(CmsService service) { this.service = service; }

    @GetMapping("/schema")
    Map<String, java.util.List<String>> schema() { return CmsWorkbook.schema(); }

    @GetMapping("/template")
    ResponseEntity<byte[]> template() throws IOException {
        return ResponseEntity.ok().cacheControl(CacheControl.noStore())
            .header(HttpHeaders.CONTENT_DISPOSITION, "attachment; filename=chineselearning-template.xlsx")
            .contentType(MediaType.parseMediaType("application/vnd.openxmlformats-officedocument.spreadsheetml.sheet"))
            .body(service.template());
    }

    @GetMapping("/batches")
    CmsService.Page list(@RequestParam(defaultValue = "0") int page) { return service.list(page); }

    @PostMapping("/batches")
    @ResponseStatus(HttpStatus.CREATED)
    CmsService.Detail create(@RequestParam(required = false) UUID copyFrom) { return service.create(copyFrom); }

    @PostMapping(path = "/import", consumes = MediaType.MULTIPART_FORM_DATA_VALUE)
    @ResponseStatus(HttpStatus.CREATED)
    CmsService.Detail upload(@RequestPart MultipartFile file) throws IOException { return service.upload(file); }

    @PostMapping("/validate")
    Map<String, java.util.List<CmsWorkbook.Issue>> validate(@RequestBody CmsWorkbook workbook) {
        return Map.of("issues", service.validate(workbook));
    }

    @GetMapping("/batches/{id}")
    CmsService.Detail get(@PathVariable UUID id) { return service.get(id); }

    @PutMapping("/batches/{id}")
    CmsService.Detail save(@PathVariable UUID id, @RequestBody CmsService.Save input) { return service.save(id, input); }

    @DeleteMapping("/batches/{id}")
    @ResponseStatus(HttpStatus.NO_CONTENT)
    void delete(@PathVariable UUID id, @RequestParam int revision) { service.delete(id, revision); }

    @PostMapping("/batches/{id}/review")
    CmsService.Detail review(@PathVariable UUID id, @RequestBody CmsService.ReviewRequest request) {
        return service.review(id, request);
    }

    @PostMapping("/batches/{id}/publish")
    CmsService.Detail publish(@PathVariable UUID id, @RequestBody CmsService.Revision input) {
        return service.publish(id, input.revision());
    }

    @PostMapping("/batches/{id}/rollback")
    CmsService.Detail rollback(@PathVariable UUID id, @RequestBody CmsService.Revision input) {
        return service.rollback(id, input.revision());
    }
}
