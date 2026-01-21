package CRT.controller;

import CRT.entity.Lesson;
import CRT.service.LessonService;
import org.springframework.web.bind.annotation.*;

import java.util.List;

@RestController
@RequestMapping("/api/lessons")
public class LessonController {

    private final LessonService service;

    public LessonController(LessonService service) {
        this.service = service;
    }

    @PostMapping
    public void addLessons(@RequestBody List<Lesson> lessons) {
        service.addLessons(lessons);
    }

    @GetMapping
    public List<Lesson> getAllLessons() {
        return service.getAllLessons();
    }

    @GetMapping("/{category}")
    public List<Lesson> getLessons(@PathVariable String category) {
        return service.getLessonsByCategory(category);
    }

    @PutMapping("/{id}")
    public Lesson updateLesson(@PathVariable String id, @RequestBody Lesson lesson) {
        return service.updateLesson(id, lesson);
    }

    @PutMapping("/category/{category}")
    public List<Lesson> updateLessonsByCategory(@PathVariable String category, @RequestBody List<Lesson> lessons) {
        return service.updateLessonsByCategory(category, lessons);
    }
}
