package com.g5.scribe.domain;
import jakarta.persistence.*;
import java.time.Instant;
import java.util.UUID;
@Entity @Table(name="scribe_drafts")
public class ScribeDraft {
 @Id public String id=UUID.randomUUID().toString();
 @Column(name="job_id",nullable=false,unique=true,length=36) public String jobId;
 @org.hibernate.annotations.JdbcTypeCode(org.hibernate.type.SqlTypes.LONGVARCHAR) @Column(name="draft_content",nullable=false) public String draftContent;
 @Column(name="updated_at",nullable=false) public Instant updatedAt;
 @Column(name="expires_at",nullable=false) public Instant expiresAt;
}