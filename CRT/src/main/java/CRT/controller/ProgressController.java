package CRT.controller;
import java.util.List;
import java.util.Map;

import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.DeleteMapping;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

import CRT.entity.Progress;
import CRT.service.ProgressService;

@RestController
@RequestMapping("/progress")
public class ProgressController {

    @Autowired
    private ProgressService progressService;

    @PostMapping("/{email}")
    public Progress saveProgress(@PathVariable String email,
                                 @RequestBody Progress progress) {
        return progressService.saveProgress(email, progress);
    }

    @PostMapping("/{email}/bulk")
    public ResponseEntity<?> saveBulkProgress(@PathVariable String email,
                                              @RequestBody List<Progress> progressList) {
        progressService.saveBulkProgress(email, progressList);
        return ResponseEntity.ok(Map.of("message", "Progress saved successfully", "count", progressList.size()));
    }

    @GetMapping("/{email}")
    public List<Progress> getProgress(@PathVariable String email) {
        return progressService.getProgress(email);
    }

    @DeleteMapping("/{email}")
    public ResponseEntity<?> clearProgress(@PathVariable String email) {
        progressService.clearAllProgress(email);
        return ResponseEntity.ok(Map.of("message", "Progress cleared successfully"));
    }

    @DeleteMapping("/{email}/{lessonId}")
    public ResponseEntity<?> deleteProgress(@PathVariable String email,
                                            @PathVariable String lessonId) {
        progressService.deleteProgress(email, lessonId);
        return ResponseEntity.ok(Map.of("message", "Lesson progress deleted"));
    }
}
