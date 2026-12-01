package com.crt.dto;

import com.crt.entity.Perfil;
import jakarta.validation.constraints.*;

public record AdminUsuarioRequest(
        @NotBlank @Size(max = 120) String nome,
        @NotBlank @Email @Size(max = 254) String email,
        @Pattern(regexp = "[0-9]{11}") String cpf,
        @Size(min = 12, max = 72) String senha,
        @NotNull Perfil perfil) {}
