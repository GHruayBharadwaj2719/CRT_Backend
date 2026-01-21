package CRT.service;

import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import CRT.entity.Progress;
import CRT.entity.User;
import CRT.repository.ProgressRepository;
import CRT.repository.UserRepository;

import java.time.LocalDateTime;
import java.util.List;
import java.util.Optional;

@Service
public class ProgressService {

    @Autowired
    private ProgressRepository progressRepository;

    @Autowired
    private UserRepository userRepository;

    public Progress saveProgress(String email, Progress progress) {
        User user = userRepository.findByEmail(email)
                .orElseThrow(() -> new RuntimeException("User not found"));

        // Check if progress for this lesson already exists
        Optional<Progress> existingOpt = progressRepository.findByUserAndLessonId(user, progress.getLessonId());

        if (existingOpt.isPresent()) {
            Progress existing = existingOpt.get();
            existing.setCompleted(progress.isCompleted());
            existing.setCompletedAt(progress.isCompleted() ? LocalDateTime.now() : null);
            existing.setCategory(progress.getCategory());
            return progressRepository.save(existing);
        }

        progress.setUser(user);
        progress.setCompletedAt(progress.isCompleted() ? LocalDateTime.now() : null);
        return progressRepository.save(progress);
    }

    @Transactional
    public void saveBulkProgress(String email, List<Progress> progressList) {
        User user = userRepository.findByEmail(email)
                .orElseThrow(() -> new RuntimeException("User not found"));

        for (Progress progress : progressList) {
            Optional<Progress> existingOpt = progressRepository.findByUserAndLessonId(user, progress.getLessonId());
            
            if (existingOpt.isPresent()) {
                Progress existing = existingOpt.get();
                existing.setCompleted(progress.isCompleted());
                existing.setCompletedAt(progress.isCompleted() ? LocalDateTime.now() : null);
                existing.setCategory(progress.getCategory());
                progressRepository.save(existing);
            } else {
                progress.setUser(user);
                progress.setCompletedAt(progress.isCompleted() ? LocalDateTime.now() : null);
                progressRepository.save(progress);
            }
        }
    }

    public List<Progress> getProgress(String email) {
        User user = userRepository.findByEmail(email)
                .orElseThrow(() -> new RuntimeException("User not found"));

        return progressRepository.findByUser(user);
    }

    @Transactional
    public void deleteProgress(String email, String lessonId) {
        User user = userRepository.findByEmail(email)
                .orElseThrow(() -> new RuntimeException("User not found"));
        
        progressRepository.deleteByUserAndLessonId(user, lessonId);
    }

    @Transactional
    public void clearAllProgress(String email) {
        User user = userRepository.findByEmail(email)
                .orElseThrow(() -> new RuntimeException("User not found"));
        
        List<Progress> userProgress = progressRepository.findByUser(user);
        progressRepository.deleteAll(userProgress);
    }
}
