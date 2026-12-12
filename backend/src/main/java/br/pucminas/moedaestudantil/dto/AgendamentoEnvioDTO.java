package br.pucminas.moedaestudantil.dto;

import jakarta.validation.constraints.Future;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Positive;
import jakarta.validation.constraints.Size;

import java.time.LocalDateTime;

/** Envio de moedas agendado pelo professor (fica pendente e pode ser cancelado até a data - funcionalidade 2.6). */
public record AgendamentoEnvioDTO(
        @NotNull(message = "Selecione o aluno.")
        Long alunoId,

        @NotNull(message = "Informe a quantidade de moedas.")
        @Positive(message = "A quantidade deve ser um número inteiro positivo.")
        Integer valor,

        @NotBlank(message = "Informe o motivo do reconhecimento.")
        @Size(max = 500, message = "O motivo deve ter no máximo 500 caracteres.")
        String motivo,

        @NotNull(message = "Informe a data e a hora do envio.")
        @Future(message = "Escolha uma data e hora futuras.")
        LocalDateTime agendadaPara) {

    public AgendamentoEnvioDTO {
        motivo = Formatos.texto(motivo);
    }
}
