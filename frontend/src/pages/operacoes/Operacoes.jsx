import { useEffect, useState } from 'react';
import Alerta from '../../components/Alerta.jsx';
import SeloSituacao from '../../components/SeloSituacao.jsx';
import { useAutenticacao } from '../../contexts/AutenticacaoContext.jsx';
import { extrairErro } from '../../services/api.js';
import { operacaoService } from '../../services/operacaoService.js';
import { formatarDataHora } from '../../utils/formatos.js';

function Detalhes({ operacao }) {
  const linhas = [];
  if (operacao.tipo === 'ENVIO_MOEDAS') linhas.push(`Para ${operacao.aluno} · ${operacao.motivo}`);
  if (operacao.tipo === 'RESGATE_VANTAGEM') linhas.push(`${operacao.vantagem}`);
  if (operacao.tipo === 'ESTORNO') linhas.push(`Estorno da operação #${operacao.operacaoOriginalId} · ${operacao.motivo}`);
  if (operacao.agendadaPara) linhas.push(`Agendada para ${formatarDataHora(operacao.agendadaPara)}`);
  if (operacao.efetivadaEm) linhas.push(`Efetivada em ${formatarDataHora(operacao.efetivadaEm)}`);
  if (operacao.canceladaEm) linhas.push(`Cancelada em ${formatarDataHora(operacao.canceladaEm)}`);
  if (operacao.motivoFalha) linhas.push(`Motivo da falha: ${operacao.motivoFalha}`);
  if (operacao.estornadaPorId) linhas.push(`Estornada pela operação #${operacao.estornadaPorId}`);
  return (
    <>
      {linhas[0]}
      {linhas.slice(1).map((linha) => <span key={linha} className="extrato__motivo">{linha}</span>)}
    </>
  );
}

/**
 * Histórico de operações (Release 3 - funcionalidade 2.6). Cada usuário vê o que solicitou e pode cancelar o que
 * ainda está pendente; o administrador vê todas as operações e pode estornar as efetivadas.
 */
export default function Operacoes() {
  const { usuario } = useAutenticacao();
  const administrador = usuario.perfil === 'ADMINISTRADOR';
  const [operacoes, setOperacoes] = useState(null);
  const [erro, setErro] = useState('');
  const [sucesso, setSucesso] = useState('');
  const [processandoId, setProcessandoId] = useState(null);

  const carregar = () => operacaoService.listar()
    .then(setOperacoes)
    .catch((e) => setErro(extrairErro(e).mensagem));

  useEffect(() => {
    carregar();
  }, []);

  async function executar(id, acao, mensagem) {
    setProcessandoId(id);
    setErro('');
    setSucesso('');
    try {
      await acao();
      setSucesso(mensagem);
      await carregar();
    } catch (e) {
      setErro(extrairErro(e).mensagem);
    } finally {
      setProcessandoId(null);
    }
  }

  function cancelar(operacao) {
    if (!window.confirm(`Cancelar a operação #${operacao.id}? Ela não será efetivada.`)) return;
    executar(operacao.id, () => operacaoService.cancelar(operacao.id), `Operação #${operacao.id} cancelada.`);
  }

  function estornar(operacao) {
    const motivo = window.prompt(`Motivo do estorno da operação #${operacao.id} (${operacao.tipoDescricao}):`);
    if (motivo === null) return;
    executar(operacao.id, () => operacaoService.estornar(operacao.id, motivo),
      `Operação #${operacao.id} estornada. Uma operação compensatória foi registrada e a original foi preservada.`);
  }

  return (
    <section>
      <div className="cabecalho-pagina">
        <div>
          <h1>{administrador ? 'Operações do sistema' : 'Minhas operações'}</h1>
          <p>
            {administrador
              ? 'Histórico de todos os envios, resgates e estornos. O estorno gera uma operação compensatória.'
              : 'Histórico das operações que você solicitou. Operações pendentes podem ser canceladas.'}
          </p>
        </div>
      </div>

      <Alerta tipo="sucesso" aoFechar={() => setSucesso('')}>{sucesso}</Alerta>
      <Alerta aoFechar={() => setErro('')}>{erro}</Alerta>

      {!operacoes ? (
        !erro && <p className="carregando">Carregando operações…</p>
      ) : operacoes.length === 0 ? (
        <div className="vazio"><p>Nenhuma operação registrada.</p></div>
      ) : (
        <div className="tabela-container">
          <table className="tabela">
            <thead>
              <tr>
                <th>#</th>
                <th>Registrada em</th>
                <th>Tipo</th>
                {administrador && <th>Solicitante</th>}
                <th>Detalhes</th>
                <th>Status</th>
                <th className="numero">Moedas</th>
                <th><span className="sr-only">Ações</span></th>
              </tr>
            </thead>
            <tbody>
              {operacoes.map((operacao) => (
                <tr key={operacao.id}>
                  <td data-rotulo="#" className="mono">{operacao.id}</td>
                  <td data-rotulo="Registrada em" className="mono">{formatarDataHora(operacao.registradaEm)}</td>
                  <td data-rotulo="Tipo">{operacao.tipoDescricao}</td>
                  {administrador && <td data-rotulo="Solicitante">{operacao.solicitante}</td>}
                  <td data-rotulo="Detalhes"><Detalhes operacao={operacao} /></td>
                  <td data-rotulo="Status"><SeloSituacao codigo={operacao.status}>{operacao.statusDescricao}</SeloSituacao></td>
                  <td data-rotulo="Moedas" className="numero">{operacao.valor?.toLocaleString('pt-BR')}</td>
                  <td>
                    <div className="acoes">
                      {operacao.cancelavel && (
                        <button type="button" className="botao botao--pequeno botao--secundario"
                                disabled={processandoId !== null} onClick={() => cancelar(operacao)}>
                          Cancelar
                        </button>
                      )}
                      {administrador && operacao.estornavel && (
                        <button type="button" className="botao botao--pequeno botao--perigo"
                                disabled={processandoId !== null} onClick={() => estornar(operacao)}>
                          {processandoId === operacao.id ? 'Estornando…' : 'Estornar'}
                        </button>
                      )}
                    </div>
                  </td>
                </tr>
              ))}
            </tbody>
          </table>
        </div>
      )}
    </section>
  );
}
