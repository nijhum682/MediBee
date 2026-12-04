package com.medibee.appointmentqueueservice.queue.service;

/**
 * Thrown when a queue session or queue entry UUID does not exist.
 */
public class QueueNotFoundException extends RuntimeException {

    public QueueNotFoundException(String message) {
        super(message);
    }
}
