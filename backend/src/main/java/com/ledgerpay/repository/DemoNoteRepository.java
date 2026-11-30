package com.ledgerpay.repository;

import com.ledgerpay.entity.DemoNote;
import org.springframework.data.jpa.repository.JpaRepository;

// <DemoNote, Long> = "for the DemoNote table, whose id is a Long"
public interface DemoNoteRepository extends JpaRepository<DemoNote, Long> {
    // empty! Spring creates save(), findAll(), findById(), delete()... automatically
}