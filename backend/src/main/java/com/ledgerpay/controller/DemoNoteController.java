package com.ledgerpay.controller;

import com.ledgerpay.dto.NoteRequest;
import com.ledgerpay.dto.NoteResponse;
import com.ledgerpay.service.DemoNoteService;
import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.tags.Tag;
import jakarta.validation.Valid;
import org.springframework.http.HttpStatus;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.PutMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.ResponseStatus;
import org.springframework.web.bind.annotation.RestController;

import java.util.List;

@RestController
@RequestMapping("/api/v1/demo/notes")
@Tag(name = "Demo", description = "Test endpoints for learning (will be removed)")
public class DemoNoteController {

    private final DemoNoteService noteService;

    public DemoNoteController(DemoNoteService noteService) {
        this.noteService = noteService;
    }

    @Operation(summary = "Save a note in the database")
    @PostMapping
    @ResponseStatus(HttpStatus.CREATED)            // 201 = "a new thing was created"
    public NoteResponse create(@Valid @RequestBody NoteRequest request) {
        return noteService.create(request.content());
    }

    @Operation(summary = "List all notes from the database")
    @GetMapping
    public List<NoteResponse> list() {
        return noteService.findAll();
    }

    @Operation(summary = "Change a note's text (updated_at changes)")
    @PutMapping("/{id}")                           // PUT = update an existing thing
    public NoteResponse update(@PathVariable("id") Long id,
                               @Valid @RequestBody NoteRequest request) {
        return noteService.update(id, request.content());
    }
}