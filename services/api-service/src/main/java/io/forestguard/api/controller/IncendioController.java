package io.forestguard.api.controller;

import java.util.List;

import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

import io.forestguard.api.dto.IncendioResponse;
import io.forestguard.api.repository.IncendioConsultaRepository;

@RestController
@RequestMapping("/api/incendios")
public class IncendioController {

    private final IncendioConsultaRepository repository;

    public IncendioController(IncendioConsultaRepository repository) {
        this.repository = repository;
    }

    @GetMapping
    public List<IncendioResponse> consultar() {
        return repository.consultarTodosConUbicacion();
    }
}