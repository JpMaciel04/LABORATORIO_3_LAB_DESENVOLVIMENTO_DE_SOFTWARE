import { useEffect, useState } from 'react';
import Alerta from '../../components/Alerta.jsx';
import Campo from '../../components/Campo.jsx';
import SeloSituacao from '../../components/SeloSituacao.jsx';
import { extrairErro } from '../../services/api.js';
import { cupomService } from '../../services/cupomService.js';
import { formatarDataHora } from '../../utils/formatos.js';

/** Conferência e confirmação dos cupons apresentados pelos alunos (Release 3 - funcionalidade 2.3). */
export default function Cupons() {
  const [resgates, setResgates] = useState(null);
  const [codigo, setCodigo] = useState('');
  const [erro, setErro] = useState('');
  const [erroCodigo, setErroCodigo] = useState('');
  const [sucesso, setSucesso] = useState('');
  const [confirmando, setConfirmando] = useState(false);

  const carregar = () => cupomService.listar()
    .then(setResgates)
    .catch((e) => setErro(extrairErro(e).mensagem));

  useEffect(() => {
    carregar();
  }, []);

  async function confirmar(evento) {
    evento.preventDefault();
    if (!codigo.trim()) {
      setErroCodigo('Informe o código apresentado pelo aluno.');
      return;
    }
    setConfirmando(true);
    setErro('');
    setErroCodigo('');
    setSucesso('');
    try {
      const resgate = await cupomService.confirmar(codigo);
      setSucesso(`Cupom ${resgate.codigoCupom} confirmado: "${resgate.vantagem}" para ${resgate.aluno ?? 'o aluno'}.`);
      setCodigo('');
      await carregar();
    } catch (e) {
      setErroCodigo(extrairErro(e).mensagem);
    } finally {
      setConfirmando(false);
    }
  }

  return (
    <section>
      <div className="cabecalho-pagina">
        <div>
          <h1>Cupons</h1>
          <p>Confirme a utilização do cupom na troca presencial e acompanhe os resgates das suas vantagens.</p>
        </div>
      </div>

      <Alerta tipo="sucesso" aoFechar={() => setSucesso('')}>{sucesso}</Alerta>
      <Alerta aoFechar={() => setErro('')}>{erro}</Alerta>

      <form className="formulario" onSubmit={confirmar} noValidate>
        <fieldset>
          <legend>Confirmar utilização</legend>
          <div className="grade">
            <Campo id="codigo" rotulo="Código do cupom" className="col-3" placeholder="XXXX-XXXX-XXXX" maxLength={20}
                   value={codigo} onChange={(e) => setCodigo(e.target.value.toUpperCase())} erro={erroCodigo} />
          </div>
          <div className="formulario__acoes">
            <button type="submit" className="botao" disabled={confirmando}>
              {confirmando ? 'Confirmando…' : 'Confirmar utilização'}
            </button>
          </div>
        </fieldset>
      </form>

      <h2 className="subtitulo">Resgates das suas vantagens</h2>
      {!resgates ? (
        !erro && <p className="carregando">Carregando cupons…</p>
      ) : resgates.length === 0 ? (
        <div className="vazio"><p>Nenhuma vantagem da sua empresa foi resgatada ainda.</p></div>
      ) : (
        <div className="tabela-container">
          <table className="tabela">
            <thead>
              <tr>
                <th>Data</th>
                <th>Aluno</th>
                <th>Vantagem</th>
                <th>Cupom</th>
                <th>Situação</th>
              </tr>
            </thead>
            <tbody>
              {resgates.map((resgate) => (
                <tr key={resgate.id}>
                  <td data-rotulo="Data" className="mono">{formatarDataHora(resgate.dataHora)}</td>
                  <td data-rotulo="Aluno">{resgate.aluno}</td>
                  <td data-rotulo="Vantagem">{resgate.vantagem}</td>
                  <td data-rotulo="Cupom"><strong className="cupom">{resgate.codigoCupom}</strong></td>
                  <td data-rotulo="Situação">
                    <SeloSituacao codigo={resgate.situacao}>{resgate.situacaoDescricao}</SeloSituacao>
                    {resgate.situacao === 'AGUARDANDO_UTILIZACAO' && (
                      <span className="extrato__motivo">Válido até {formatarDataHora(resgate.validoAte)}</span>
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
