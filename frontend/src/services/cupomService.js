import api from './api';

/** Conferência de cupons pela empresa parceira (Release 3 - funcionalidade 2.3). */
export const cupomService = {
  listar: () => api.get('/cupons').then((resposta) => resposta.data),
  confirmar: (codigo) => api.post(`/cupons/${encodeURIComponent(codigo.trim())}/confirmacao`).then((resposta) => resposta.data),
};
