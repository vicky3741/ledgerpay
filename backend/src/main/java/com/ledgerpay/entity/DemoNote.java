package com.ledgerpay.entity;

import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.GeneratedValue;
import jakarta.persistence.GenerationType;
import jakarta.persistence.Id;
import jakarta.persistence.Table;

@Entity                                   // this class = a table
@Table(name = "demo_notes")               // the table's name in MySQL
public class DemoNote extends BaseEntity {   // gets created_at + updated_at from the parent

    @Id                                                   // primary key
    @GeneratedValue(strategy = GenerationType.IDENTITY)   // MySQL AUTO_INCREMENT (1, 2, 3...)
    private Long id;

    @Column(nullable = false, length = 200)               // VARCHAR(200) NOT NULL
    private String content;

    protected DemoNote() {                // JPA needs an empty constructor
    }

    public DemoNote(String content) {
        this.content = content;
    }

    public Long getId() {
        return id;
    }

    public String getContent() {
        return content;
    }

    public void setContent(String content) {
        this.content = content;
    }
}