package com.crt.controller;

import com.crt.dto.AdminUsuarioRequest;
import com.crt.dto.UsuarioResponse;
import com.crt.dto.UsuariosPageResponse;
import com.crt.service.AdminApplicationService;
import jakarta.validation.Valid;
import lombok.RequiredArgsConstructor;
import org.springframework.http.HttpStatus;
import org.springframework.web.bind.annotation.*;

@RestController
@RequestMapping("/admin")
@RequiredArgsConstructor
public class AdminController {
    private final AdminApplicationService service;

    @GetMapping("/usuarios")
    public UsuariosPageResponse usuarios(
            @RequestParam(defaultValue = "0") int page,
            @RequestParam(defaultValue = "20") int size) {
        return service.listarUsuarios(page, size);
    }

    @GetMapping("/usuarios/{id}")
    public UsuarioResponse usuario(@PathVariable Long id) {
        return service.consultar(id);
    }

    @PostMapping("/usuarios")
    @ResponseStatus(HttpStatus.CREATED)
    public UsuarioResponse cadastrar(@Valid @RequestBody AdminUsuarioRequest request) {
        return service.cadastrar(request);
    }

    @PutMapping("/usuarios/{id}")
    public UsuarioResponse editar(
            @PathVariable Long id, @Valid @RequestBody AdminUsuarioRequest request) {
        return service.editar(id, request);
    }

    @DeleteMapping("/usuarios/{id}")
    @ResponseStatus(HttpStatus.NO_CONTENT)
    public void excluir(@PathVariable Long id) {
        service.excluir(id);
    }
}
