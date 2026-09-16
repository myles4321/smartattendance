package com.smartattendance.recognition;

/**
 * A student's face embedding loaded from the database for matching.
 *
 * @param studentId  the student's database primary key
 * @param embedding  the face embedding vector extracted by the recognition model
 */
public record StudentEmbedding(Long studentId, float[] embedding) {}
