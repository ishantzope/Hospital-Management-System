package com.example.hospital.scheduler;

import com.example.hospital.model.History;
import com.example.hospital.model.Patient;
import com.example.hospital.repository.HistoryRepository;
import com.example.hospital.repository.PatientRepository;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.scheduling.annotation.Scheduled;
import org.springframework.stereotype.Component;

import java.time.LocalDateTime;
import java.time.format.DateTimeFormatter;
import java.util.List;

@Component
public class BillingScheduler {

    @Autowired
    private PatientRepository patientRepo;

    @Autowired
    private HistoryRepository historyRepo;

    private final DateTimeFormatter formatter = DateTimeFormatter.ofPattern("dd/MM/yyyy, HH:mm:ss");

    @Scheduled(cron = "0 0 0 * * ?")
    public void applyLateFees() {
        List<Patient> patients = patientRepo.findAll();
        String now = LocalDateTime.now().format(formatter);
        for (Patient patient : patients) {
            double currentBill = patient.getPendingBill();
            if (currentBill > 0) {
                double lateFee = Math.round((currentBill * 0.02) * 100.0) / 100.0;
                patient.setPendingBill(currentBill + lateFee);
                patientRepo.save(patient);
                historyRepo.save(new History("Automated 2% late fee of ₹" + lateFee + " applied to patient " + patient.getUsername(), now));
            }
        }
    }
}
