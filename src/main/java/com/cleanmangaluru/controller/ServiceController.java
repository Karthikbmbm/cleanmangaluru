package com.cleanmangaluru.controller;

import com.cleanmangaluru.entity.Service;
import com.cleanmangaluru.service.ServiceService;

import org.springframework.web.bind.annotation.*;

import java.util.List;
import java.util.Optional;

@RestController
@RequestMapping("/api/services")
public class ServiceController {

    private final ServiceService serviceService;

    public ServiceController(ServiceService serviceService) {
        this.serviceService = serviceService;
    }

    @GetMapping
    public List<Service> getAllServices() {
        return serviceService.getAllServices();
    }

    @GetMapping("/{serviceId}")
    public Optional<Service> getServiceById(@PathVariable Long serviceId) {
        return serviceService.getServiceById(serviceId);
    }
}