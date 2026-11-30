package com.ledgerpay.service;

import com.ledgerpay.dto.NoteResponse;
import com.ledgerpay.entity.DemoNote;
import com.ledgerpay.exception.ResourceNotFoundException;
import com.ledgerpay.repository.DemoNoteRepository;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.util.ArrayList;
import java.util.List;

@Service
public class DemoNoteService {

    private static final Logger log = LoggerFactory.getLogger(DemoNoteService.class);

    private final DemoNoteRepository noteRepository;

    public DemoNoteService(DemoNoteRepository noteRepository) {   // Spring injects the repository
        this.noteRepository = noteRepository;
    }

    @Transactional                                  // all DB work here = one unit (more in Phase 4)
    public NoteResponse create(String content) {
        DemoNote saved = noteRepository.save(new DemoNote(content));   // → INSERT
        log.info("Note created: id={}", saved.getId());
        return toResponse(saved);
    }

    @Transactional(readOnly = true)                 // only reading, no changes
    public List<NoteResponse> findAll() {
        List<NoteResponse> result = new ArrayList<>();
        for (DemoNote note : noteRepository.findAll()) {                // → SELECT
            result.add(toResponse(note));
        }
        log.debug("Listed {} notes", result.size());
        return result;
    }

    @Transactional
    public NoteResponse update(Long id, String content) {
        DemoNote note = noteRepository.findById(id)                     // → SELECT ... WHERE id = ?
                .orElseThrow(() -> new ResourceNotFoundException("Note " + id + " not found"));
        note.setContent(content);
        DemoNote saved = noteRepository.saveAndFlush(note);             // → UPDATE now (fills updated_at)
        log.info("Note updated: id={}", id);
        return toResponse(saved);
    }

    private NoteResponse toResponse(DemoNote note) {                    // entity → DTO
        return new NoteResponse(note.getId(), note.getContent(),
                note.getCreatedAt(), note.getUpdatedAt());
    }
}