package com.example.hospital.controller;

import com.example.hospital.service.NotificationService;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.RestController;
import org.springframework.web.servlet.mvc.method.annotation.SseEmitter;

@RestController
public class NotificationController {

    @Autowired
    private NotificationService notificationService;

    @GetMapping("/notification/stream")
    public SseEmitter stream() {
        SseEmitter emitter = new SseEmitter(600000L);
        notificationService.addEmitter(emitter);
        return emitter;
    }
}
