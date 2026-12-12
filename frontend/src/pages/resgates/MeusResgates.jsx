import { useEffect, useState } from 'react';
import { Link } from 'react-router-dom';
import Alerta from '../../components/Alerta.jsx';
import SeloSituacao from '../../components/SeloSituacao.jsx';
import { extrairErro } from '../../services/api.js';
import { transacaoService } from '../../services/transacaoService.js';
import { formatarDataHora, formatarMoedas } from '../../utils/formatos.js';

function Detalhe({ resgate }) {
  switch (resgate.situacao) {
    case 'AGUARDANDO_UTILIZACAO':
      return <>Válido até {formatarDataHora(resgate.validoAte)}</>;
    case 'CONFIRMADO':
      return <>Utilizado em {formatarDataHora(resgate.dataUtilizacao)}</>;
    case 'CANCELADO':
      return <>{resgate.motivoCancelamento} As moedas foram devolvidas.</>;
    case 'EXPIRADO':
      return <>Venceu em {formatarDataHora(resgate.validoAte)} sem ser utilizado.</>;
    default:
      return null;
  }
}

/** Resgates do aluno e a situação de cada cupom (Release 3 - funcionalidade 2.3). */
export default function MeusResgates() {
  const [resgates, setResgates] = useState(null);
  const [erro, setErro] = useState('');
  const [sucesso, setSucesso] = useState('');
  const [cancelandoId, setCancelandoId] = useState(null);

  const carregar = () => transacaoService.listarResgates()
    .then(setResgates)
    .catch((e) => setErro(extrairErro(e).mensagem));

  useEffect(() => {
    carregar();
  }, []);

  async function cancelar(resgate) {
    if (!window.confirm(`Cancelar o resgate de "${resgate.vantagem}"? O cupom ${resgate.codigoCupom} deixará de valer e ${formatarMoedas(resgate.valor)} voltarão ao seu saldo.`)) return;

    setCancelandoId(resgate.id);
    setErro('');
    setSucesso('');
    try {
      const estorno = await transacaoService.cancelarResgate(resgate.id);
      setSucesso(`Resgate cancelado. ${formatarMoedas(estorno.valor)} devolvidas ao seu saldo.`);
      await carregar();
    } catch (e) {
      setErro(extrairErro(e).mensagem);
    } finally {
      setCancelandoId(null);
    }
  }

  return (
    <section>
      <div className="cabecalho-pagina">
        <div>
          <h1>Meus resgates</h1>
          <p>Acompanhe seus cupons: aguardando utilização, confirmados, cancelados ou expirados.</p>
        </div>
        <Link to="/vantagens" className="botao botao--secundario">Ver vantagens</Link>
      </div>

      <Alerta tipo="sucesso" aoFechar={() => setSucesso('')}>{sucesso}</Alerta>
      <Alerta aoFechar={() => setErro('')}>{erro}</Alerta>

      {!resgates ? (
        !erro && <p className="carregando">Carregando resgates…</p>
      ) : resgates.length === 0 ? (
        <div className="vazio">
          <p>Você ainda não resgatou nenhuma vantagem.</p>
        </div>
      ) : (
        <div className="tabela-container">
          <table className="tabela">
            <thead>
              <tr>
                <th>Data</th>
                <th>Vantagem</th>
                <th>Cupom</th>
                <th>Situação</th>
                <th className="numero">Moedas</th>
                <th><span className="sr-only">Ações</span></th>
              </tr>
            </thead>
            <tbody>
              {resgates.map((resgate) => (
                <tr key={resgate.id}>
                  <td data-rotulo="Data" className="mono">{formatarDataHora(resgate.dataHora)}</td>
                  <td data-rotulo="Vantagem">
                    {resgate.vantagem}
                    <span className="extrato__motivo">{resgate.empresa}</span>
                  </td>
                  <td data-rotulo="Cupom"><strong className="cupom">{resgate.codigoCupom}</strong></td>
                  <td data-rotulo="Situação">
                    <SeloSituacao codigo={resgate.situacao}>{resgate.situacaoDescricao}</SeloSituacao>
                    <span className="extrato__motivo"><Detalhe resgate={resgate} /></span>
                  </td>
                  <td data-rotulo="Moedas" className="numero">{resgate.valor.toLocaleString('pt-BR')}</td>
                  <td>
                    {resgate.cancelavel && (
                      <button type="button" className="botao botao--pequeno botao--perigo"
                              disabled={cancelandoId !== null} onClick={() => cancelar(resgate)}>
                        {cancelandoId === resgate.id ? 'Cancelando…' : 'Cancelar'}
                      </button>
                    )}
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
