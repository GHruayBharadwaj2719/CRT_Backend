package CRT.service;

import CRT.dto.LessonResponse;
import CRT.entity.Lesson;
import CRT.repository.LessonRepository;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.util.ArrayList;
import java.util.List;
@Service
public class LessonService {

    private final LessonRepository repo;

    public LessonService(LessonRepository repo) {
        this.repo = repo;
    }

    @Transactional
    public void addLessons(List<Lesson> lessons) {
        for (Lesson lesson : lessons) {
            if (!repo.existsById(lesson.getId())) {
                repo.save(lesson);
            }
        }
    }

    public List<Lesson> getLessonsByCategory(String category) {
        // First try to find by category
        List<Lesson> lessons = repo.findByCategoryIgnoreCase(category);
        
        // If no results and looking for coding, try finding by ID prefix (c followed by number)
        if (lessons.isEmpty() && "coding".equalsIgnoreCase(category)) {
            List<Lesson> allCLessons = repo.findByIdStartingWith("c");
            // Filter to only include lessons where id matches c+number pattern (c1, c2, c10, etc)
            lessons = allCLessons.stream()
                    .filter(l -> l.getId().matches("c\\d+.*") && l.getCategory() == null)
                    .toList();
        }
        
        return lessons;
    }

    public List<Lesson> getAllLessons() {
        return repo.findAll();
    }

    public List<Lesson> getLessonsByCategoryAndLanguage(String category, String language) {
        return repo.findByCategoryAndLanguage(category, language);
    }

    public List<Lesson> getLessonsByLanguage(String language) {
        return repo.findByLanguage(language);
    }

    @Transactional
    public Lesson updateLesson(String id, Lesson updatedLesson) {
        return repo.findById(id).map(lesson -> {
            if (updatedLesson.getCategory() != null) {
                lesson.setCategory(updatedLesson.getCategory());
            }
            if (updatedLesson.getTitle() != null) {
                lesson.setTitle(updatedLesson.getTitle());
            }
            if (updatedLesson.getDuration() != null) {
                lesson.setDuration(updatedLesson.getDuration());
            }
            if (updatedLesson.getLanguage() != null) {
                lesson.setLanguage(updatedLesson.getLanguage());
            }
            if (updatedLesson.getTopics() != null) {
                lesson.setTopics(updatedLesson.getTopics());
            }
            if (updatedLesson.getNotes() != null) {
                lesson.setNotes(updatedLesson.getNotes());
            }
            if (updatedLesson.getProblems() != null) {
                lesson.setProblems(updatedLesson.getProblems());
            }
            return repo.save(lesson);
        }).orElseThrow(() -> new RuntimeException("Lesson not found with id: " + id));
    }

    @Transactional
    public List<Lesson> updateLessonsByCategory(String category, List<Lesson> lessons) {
        List<Lesson> updatedLessons = new ArrayList<>();
        for (Lesson lesson : lessons) {
            lesson.setCategory(category);
            if (lesson.getId() != null && repo.existsById(lesson.getId())) {
                updatedLessons.add(updateLesson(lesson.getId(), lesson));
            } else {
                updatedLessons.add(repo.save(lesson));
            }
        }
        return updatedLessons;
    }
}
