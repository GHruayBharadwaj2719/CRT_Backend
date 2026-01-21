package CRT.controller;

import CRT.entity.Notes;
import CRT.service.NoteService;
import org.springframework.web.bind.annotation.*;

import java.util.List;

@RestController
@RequestMapping("/api/notes")
public class NoteController {

    private final NoteService noteService;

    public NoteController(NoteService noteService) {
        this.noteService = noteService;
    }

    @GetMapping
    public List<Notes> getAllNotes() {
        return noteService.getAllNotes();
    }

    @GetMapping("/lesson/{lessonId}")
    public List<Notes> getNotesByLessonId(@PathVariable String lessonId) {
        return noteService.getNotesByLessonId(lessonId);
    }

    @GetMapping("/language/{language}")
    public List<Notes> getNotesByLanguage(@PathVariable String language) {
        return noteService.getNotesByLanguage(language);
    }

    @GetMapping("/lesson/{lessonId}/language/{language}")
    public List<Notes> getNotesByLessonIdAndLanguage(@PathVariable String lessonId, @PathVariable String language) {
        return noteService.getNotesByLessonIdAndLanguage(lessonId, language);
    }

    @PostMapping
    public Notes addNote(@RequestBody Notes note) {
        return noteService.addNote(note);
    }

    @PostMapping("/bulk")
    public List<Notes> addNotes(@RequestBody List<Notes> notes) {
        return noteService.addNotes(notes);
    }

    @DeleteMapping("/{id}")
    public void deleteNote(@PathVariable Long id) {
        noteService.deleteNote(id);
    }
}
