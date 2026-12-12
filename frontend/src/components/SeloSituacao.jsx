/** Cor do selo de acordo com a situação do resgate (2.3) ou o status da operação (2.6). */
const CLASSES = {
  AGUARDANDO_UTILIZACAO: 'selo--aviso',
  SOLICITADO: 'selo--aviso',
  PENDENTE: 'selo--aviso',
  EM_EXECUCAO: 'selo--aviso',
  CONFIRMADO: 'selo--ativo',
  EFETIVADA: 'selo--ativo',
  CANCELADO: 'selo--neutro',
  CANCELADA: 'selo--neutro',
  EXPIRADO: 'selo--neutro',
  FALHOU: 'selo--erro',
  ESTORNADA: 'selo--estorno',
};

export default function SeloSituacao({ codigo, children }) {
  return <span className={`selo ${CLASSES[codigo] ?? 'selo--neutro'}`}>{children}</span>;
}
