import api from './api';

const RECURSO = '/operacoes';

/** Histórico, agendamento, cancelamento e estorno de operações (Release 3 - funcionalidade 2.6). */
export const operacaoService = {
  listar: () => api.get(RECURSO).then((resposta) => resposta.data),
  agendarEnvio: (envio) => api.post(`${RECURSO}/envios`, envio).then((resposta) => resposta.data),
  cancelar: (id) => api.post(`${RECURSO}/${id}/cancelamento`).then((resposta) => resposta.data),
  estornar: (id, motivo) => api.post(`${RECURSO}/${id}/estorno`, { motivo }).then((resposta) => resposta.data),
};
