package io.forestguard.aemet.controller;

import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

import io.forestguard.aemet.service.AemetImportService;

@RestController
@RequestMapping("/api/aemet")
public class AemetImportController {

    private final AemetImportService service;

    public AemetImportController(AemetImportService service) {
        this.service = service;
    }

    @PostMapping("/importar")
    public AemetImportService.Resultado importar() throws Exception {
        return service.importar();
    }
    
    @PostMapping("/importar/online")
    public AemetImportService.Resultado importarOnline() throws Exception {
        return service.importarOnline();
    }
}