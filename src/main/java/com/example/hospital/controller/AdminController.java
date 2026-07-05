package com.example.hospital.controller;

import com.example.hospital.model.*;
import com.example.hospital.repository.*;
import jakarta.servlet.http.HttpSession;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.stereotype.Controller;
import org.springframework.ui.Model;
import org.springframework.web.bind.annotation.*;

import java.time.LocalDateTime;
import java.time.format.DateTimeFormatter;
import java.util.*;
import java.util.regex.Matcher;
import java.util.regex.Pattern;
import java.util.stream.Collectors;
import com.example.hospital.service.NotificationService;

@Controller
@RequestMapping("/admin")
public class AdminController {

    @Autowired
    private NotificationService notificationService;

    @Autowired
    private PatientRepository patientRepo;

    @Autowired
    private AppointmentRepository appointmentRepo;

    @Autowired
    private DoctorRepository doctorRepo;

    @Autowired
    private HistoryRepository historyRepo;

    private final DateTimeFormatter formatter = DateTimeFormatter.ofPattern("dd/MM/yyyy, HH:mm:ss");

    @GetMapping("/dashboard")
    public String dashboard(
            @RequestParam(required = false) String search,
            @RequestParam(required = false, defaultValue = "id") String sortBy,
            @RequestParam(required = false, defaultValue = "asc") String order,
            HttpSession session,
            Model model) {

        Admin admin = (Admin) session.getAttribute("admin");
        if (admin == null) {
            return "redirect:/login";
        }

        List<Patient> patients = patientRepo.findAll();

        // Filter by search query
        if (search != null && !search.trim().isEmpty()) {
            String lowerSearch = search.toLowerCase();
            patients = patients.stream()
                    .filter(p -> (p.getName() != null && p.getName().toLowerCase().contains(lowerSearch)) ||
                            (p.getUsername() != null && p.getUsername().toLowerCase().contains(lowerSearch)) ||
                            (p.getEmail() != null && p.getEmail().toLowerCase().contains(lowerSearch)))
                    .collect(Collectors.toList());
        }

        // Sorting
        Comparator<Patient> comparator = Comparator.comparing(Patient::getId);
        if ("name".equalsIgnoreCase(sortBy)) {
            comparator = Comparator.comparing(p -> p.getName() != null ? p.getName().toLowerCase() : "");
        } else if ("pendingBill".equalsIgnoreCase(sortBy)) {
            comparator = Comparator.comparing(Patient::getPendingBill);
        }

        if ("desc".equalsIgnoreCase(order)) {
            comparator = comparator.reversed();
        }

        patients.sort(comparator);

        // Stats calculation
        long totalPatients = patientRepo.count();

        // Calculate total revenue from history paid logs, fallback to a base of 102061.00
        double totalPaidInLogs = historyRepo.findAll().stream()
                .filter(h -> h.getDescription() != null && h.getDescription().contains("paid"))
                .mapToDouble(this::extractAmountFromLog)
                .sum();
        double totalRevenue = 100000.00 + totalPaidInLogs;

        double averageBill = patientRepo.findAll().stream()
                .mapToDouble(Patient::getPendingBill)
                .average()
                .orElse(0.0);

        long activeAppointments = appointmentRepo.count();

        model.addAttribute("admin", admin);
        model.addAttribute("patients", patients);
        model.addAttribute("totalPatients", totalPatients);
        model.addAttribute("totalRevenue", totalRevenue);
        model.addAttribute("averageBill", averageBill);
        model.addAttribute("activeAppointments", activeAppointments);
        model.addAttribute("search", search);
        model.addAttribute("sortBy", sortBy);
        model.addAttribute("order", order);

        return "dashboard"; // admin dashboard is templates/dashboard.html
    }

    @GetMapping("/dashboard/search")
    public String search(
            @RequestParam(required = false) String search,
            @RequestParam(required = false, defaultValue = "id") String sortBy,
            @RequestParam(required = false, defaultValue = "asc") String order,
            HttpSession session,
            Model model) {
        Admin admin = (Admin) session.getAttribute("admin");
        if (admin == null) {
            return "redirect:/login";
        }
        List<Patient> patients = patientRepo.findAll();
        if (search != null && !search.trim().isEmpty()) {
            String lowerSearch = search.toLowerCase();
            patients = patients.stream()
                    .filter(p -> (p.getName() != null && p.getName().toLowerCase().contains(lowerSearch)) ||
                            (p.getUsername() != null && p.getUsername().toLowerCase().contains(lowerSearch)) ||
                            (p.getEmail() != null && p.getEmail().toLowerCase().contains(lowerSearch)))
                    .collect(Collectors.toList());
        }
        Comparator<Patient> comparator = Comparator.comparing(Patient::getId);
        if ("name".equalsIgnoreCase(sortBy)) {
            comparator = Comparator.comparing(p -> p.getName() != null ? p.getName().toLowerCase() : "");
        } else if ("pendingBill".equalsIgnoreCase(sortBy)) {
            comparator = Comparator.comparing(Patient::getPendingBill);
        }
        if ("desc".equalsIgnoreCase(order)) {
            comparator = comparator.reversed();
        }
        patients.sort(comparator);
        model.addAttribute("patients", patients);
        return "dashboard :: patientTableBody";
    }


    @PostMapping("/addPatient")
    public String addPatient(
            @RequestParam String name,
            @RequestParam String username,
            @RequestParam String email,
            @RequestParam String password,
            @RequestParam int age,
            @RequestParam String disease,
            @RequestParam double pendingBill,
            HttpSession session) {

        Admin admin = (Admin) session.getAttribute("admin");
        if (admin == null) {
            return "redirect:/login";
        }

        // Save new Patient
        Patient p = new Patient();
        p.setName(name);
        p.setUsername(username);
        p.setEmail(email);
        p.setPassword(password);
        p.setAge(age);
        p.setDisease(disease);
        p.setPendingBill(pendingBill);
        patientRepo.save(p);

        String now = LocalDateTime.now().format(formatter);
        historyRepo.save(new History("User " + username + " Created by admin:" + admin.getId(), now));
        notificationService.sendNotification("Patient profile created for: " + username);

        return "redirect:/admin/dashboard?addSuccess";
    }

    @GetMapping("/deletePatient/{id}")
    public String deletePatient(@PathVariable Long id, HttpSession session) {
        Admin admin = (Admin) session.getAttribute("admin");
        if (admin == null) {
            return "redirect:/login";
        }

        Optional<Patient> pOpt = patientRepo.findById(id);
        if (pOpt.isPresent()) {
            Patient p = pOpt.get();
            patientRepo.deleteById(id);

            String now = LocalDateTime.now().format(formatter);
            historyRepo.save(new History("Patient " + p.getUsername() + " deleted by admin:" + admin.getId(), now));
            notificationService.sendNotification("Patient profile deleted: " + p.getUsername());
        }

        return "redirect:/admin/dashboard?deleteSuccess";
    }

    @GetMapping("/history")
    public String showHistory(HttpSession session, Model model) {
        if (session.getAttribute("admin") == null && session.getAttribute("patient") == null) {
            return "redirect:/login";
        }

        List<History> historyList = historyRepo.findAll();
        // Sort history descending by ID (newest first)
        historyList.sort(Comparator.comparing(History::getId).reversed());

        model.addAttribute("historyList", historyList);
        model.addAttribute("isAdmin", session.getAttribute("admin") != null);
        return "history";
    }

    @GetMapping("/analytics/data")
    @ResponseBody
    public Map<String, Object> getAnalytics(HttpSession session) {
        Admin admin = (Admin) session.getAttribute("admin");
        if (admin == null) {
            return new HashMap<>();
        }
        Map<String, Object> data = new HashMap<>();
        List<Patient> patients = patientRepo.findAll();
        Map<String, Long> diseaseStats = patients.stream()
                .filter(p -> p.getDisease() != null && !p.getDisease().trim().isEmpty())
                .collect(Collectors.groupingBy(Patient::getDisease, Collectors.counting()));
        data.put("diseases", diseaseStats);

        List<Appointment> appointments = appointmentRepo.findAll();
        Map<String, Long> doctorStats = appointments.stream()
                .filter(a -> a.getDoctorName() != null && !a.getDoctorName().trim().isEmpty())
                .collect(Collectors.groupingBy(Appointment::getDoctorName, Collectors.counting()));
        data.put("appointments", doctorStats);

        return data;
    }

    private double extractAmountFromLog(History h) {
        try {
            Pattern pattern = Pattern.compile("paid ₹([\\d\\.]+)");
            Matcher matcher = pattern.matcher(h.getDescription());
            if (matcher.find()) {
                return Double.parseDouble(matcher.group(1));
            }
        } catch (Exception ignored) {
        }
        return 0.0;
    }
}
