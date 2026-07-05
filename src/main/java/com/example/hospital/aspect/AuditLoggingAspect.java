package com.example.hospital.aspect;

import com.example.hospital.model.History;
import com.example.hospital.model.Appointment;
import com.example.hospital.repository.HistoryRepository;
import org.aspectj.lang.JoinPoint;
import org.aspectj.lang.annotation.AfterReturning;
import org.aspectj.lang.annotation.Aspect;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.stereotype.Component;

import java.time.LocalDateTime;
import java.time.format.DateTimeFormatter;

@Aspect
@Component
public class AuditLoggingAspect {

    @Autowired
    private HistoryRepository historyRepo;

    private final DateTimeFormatter formatter = DateTimeFormatter.ofPattern("dd/MM/yyyy, HH:mm:ss");

    @AfterReturning(pointcut = "execution(* org.springframework.data.jpa.repository.JpaRepository.save(..)) && args(entity)", returning = "savedEntity")
    public void logSave(JoinPoint joinPoint, Object entity, Object savedEntity) {
        if (entity instanceof Appointment) {
            Appointment app = (Appointment) entity;
            String now = LocalDateTime.now().format(formatter);
            historyRepo.save(new History("AOP Audit: Care schedule created/updated for patient ID " + app.getPatientId() + " with doctor " + app.getDoctorName(), now));
        }
    }
}
