package CRT.service;

import CRT.entity.Notes;
import CRT.repository.NoteRepository;
import org.springframework.stereotype.Service;

import java.util.List;

@Service
public class NoteService {

    private final NoteRepository noteRepository;

    public NoteService(NoteRepository noteRepository) {
        this.noteRepository = noteRepository;
    }

    public List<Notes> getAllNotes() {
        return noteRepository.findAll();
    }

    public List<Notes> getNotesByLessonId(String lessonId) {
        return noteRepository.findByLessonId(lessonId);
    }

    public List<Notes> getNotesByLanguage(String language) {
        return noteRepository.findByLanguage(language);
    }

    public List<Notes> getNotesByLessonIdAndLanguage(String lessonId, String language) {
        return noteRepository.findByLessonIdAndLanguage(lessonId, language);
    }

    public Notes addNote(Notes note) {
        return noteRepository.save(note);
    }

    public List<Notes> addNotes(List<Notes> notes) {
        return noteRepository.saveAll(notes);
    }

    public void deleteNote(Long id) {
        noteRepository.deleteById(id);
    }
}
