package br.pucminas.moedaestudantil.dto;

import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.Size;

/** Justificativa do estorno administrativo (funcionalidade 2.6). */
public record EstornoDTO(
        @NotBlank(message = "Informe o motivo do estorno.")
        @Size(max = 500, message = "O motivo deve ter no máximo 500 caracteres.")
        String motivo) {

    public EstornoDTO {
        motivo = Formatos.texto(motivo);
    }
}
