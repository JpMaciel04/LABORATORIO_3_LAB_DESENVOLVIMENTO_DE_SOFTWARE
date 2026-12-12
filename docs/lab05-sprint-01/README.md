# Lab05S01 — Sistema de Moeda Estudantil (Release 3)

**PUC Minas — Engenharia de Software — Laboratório de Desenvolvimento de Software**
Profa. Milena Menezes Adão — Segundo Semestre/2026

Entrega da Sprint 1 do Laboratório 5:

1. Seleção de **duas funcionalidades** e identificação dos problemas de projeto envolvidos.
2. Definição e **justificativa dos padrões** (GoF, sustentados pelos princípios GRASP) de cada uma, com o problema, as responsabilidades e a integração com a arquitetura existente.
3. **Diagrama de Estados** do objeto relevante de cada funcionalidade.
4. **Diagrama de Visão Geral** (visão geral da interação) do fluxo de cada funcionalidade.

| Funcionalidade escolhida | Padrão GoF | Objeto do diagrama de estados |
|---|---|---|
| **2.3 Controle do ciclo de vida dos resgates** | **State** | `ResgateVantagem` |
| **2.6 Histórico e reversão de operações** | **Command** | `RegistroOperacao` |

**Por que essas duas:** ambas evoluem diretamente o núcleo financeiro já implementado (`ResgateVantagem`, `Transacao`, `Conta`, `ResgateService`, `MoedaService`) e se complementam: o estorno de um resgate (2.6) é exatamente a transição *Aguardando utilização → Cancelado* do ciclo de vida (2.3). Cada uma tem um objeto com ciclo de vida real, o que dá sentido aos diagramas de estados pedidos.

## Artefatos

| Artefato | Fonte | Imagem |
|---|---|---|
| Diagrama de Estados — Resgate (2.3) | [diagrama-estados-resgate.puml](diagrama-estados-resgate.puml) | [png](diagrama-estados-resgate.png) · [svg](diagrama-estados-resgate.svg) |
| Diagrama de Visão Geral — Resgate (2.3) | [visao-geral-resgate.puml](visao-geral-resgate.puml) | [png](visao-geral-resgate.png) · [svg](visao-geral-resgate.svg) |
| Diagrama de Estados — Operação (2.6) | [diagrama-estados-operacao.puml](diagrama-estados-operacao.puml) | [png](diagrama-estados-operacao.png) · [svg](diagrama-estados-operacao.svg) |
| Diagrama de Visão Geral — Operação (2.6) | [visao-geral-operacao.puml](visao-geral-operacao.puml) | [png](visao-geral-operacao.png) · [svg](visao-geral-operacao.svg) |
| Diagrama de Classes (planejado) — integração dos padrões | [diagrama-classes-padroes.puml](diagrama-classes-padroes.puml) | [png](diagrama-classes-padroes.png) · [svg](diagrama-classes-padroes.svg) |

Para regerar as imagens:

```
java -DPLANTUML_LIMIT_SIZE=16384 -jar plantuml.jar -charset UTF-8 -tpng docs/lab05-sprint-01/*.puml
```

---

## 1. Funcionalidade 2.3 — Controle do ciclo de vida dos resgates

### 1.1 Problema identificado

Hoje um resgate (`ResgateVantagem`) nasce e termina no mesmo instante: o `ResgateService` debita o saldo, grava a transação com o código do cupom e envia os e-mails. Não há como saber se o cupom foi usado, cancelado ou se venceu.

A nova funcionalidade exige cinco situações (**Solicitado**, **Aguardando utilização**, **Confirmado**, **Cancelado**, **Expirado**), cada uma com regras próprias sobre quais operações são permitidas e o que acontece ao entrar nela (devolver moedas, notificar, invalidar o cupom).

A solução ingênua seria um campo `status` e, em cada método (`confirmar`, `cancelar`, `expirar`...), um `if/switch` sobre esse campo:

```java
public void cancelar() {
    if (status == CONFIRMADO || status == EXPIRADO || status == CANCELADO) throw ...;
    if (status == AGUARDANDO) conta.creditar(valor);
    ...
}
```

Isso espalha a mesma regra por vários métodos e serviços, cria condicionais extensas e obriga a alterar todos eles a cada estado novo (ex.: um futuro "Em análise"). É o **desafio de projeto** do enunciado: *organizar comportamentos e regras de transição sem concentrar condições em estruturas condicionais extensas*.

### 1.2 Padrão escolhido: **State (GoF)**

Cada estado vira uma classe que implementa a interface `EstadoResgate`. O `ResgateVantagem` (o *Context*) guarda o estado atual e **delega** a ele cada operação. O estado decide se a operação é válida e qual é o próximo estado.

| Papel do padrão | Classe no sistema |
|---|---|
| Context | `ResgateVantagem` (entidade existente, alterada) |
| State | `EstadoResgate` (interface) + `EstadoResgateBase` (classe abstrata que recusa tudo por padrão) |
| ConcreteState | `Solicitado`, `AguardandoUtilizacao`, `Confirmado`, `Cancelado`, `Expirado` |

```java
public class ResgateVantagem extends Transacao {
    @Enumerated(EnumType.STRING)
    private SituacaoResgate situacao = SituacaoResgate.SOLICITADO;

    public void confirmar(EmpresaParceira empresa) { situacao.estado().confirmar(this, empresa); }
    public void cancelar(String motivo)           { situacao.estado().cancelar(this, motivo); }
    public void expirar()                         { situacao.estado().expirar(this); }
    public void mudarSituacao(SituacaoResgate nova) { this.situacao = nova; }  // usado só pelos estados
}

abstract class EstadoResgateBase implements EstadoResgate {
    public void confirmar(ResgateVantagem r, EmpresaParceira e) { throw new TransicaoInvalidaException(...); }
    public void cancelar(ResgateVantagem r, String m)           { throw new TransicaoInvalidaException(...); }
    ...
}

class AguardandoUtilizacao extends EstadoResgateBase {
    @Override public void cancelar(ResgateVantagem r, String motivo) {
        r.registrarCancelamento(motivo);
        r.mudarSituacao(SituacaoResgate.CANCELADO);  // as moedas voltam por uma transação de estorno (EstornoService)
    }
    @Override public void confirmar(ResgateVantagem r, EmpresaParceira e) { ... }
    @Override public void expirar(ResgateVantagem r) { ... }
}
```

**Persistência:** o estado é gravado como texto em uma nova coluna `transacao.situacao` (e `valido_ate`), pela migração Flyway `V4__ciclo_vida_resgate_e_historico_operacoes.sql`. A enum `SituacaoResgate` faz a ponte entre o valor persistido e o objeto de estado (`situacao.estado()`). Assim o JPA continua mapeando um valor simples, e o comportamento fica nas classes de estado. Resgates antigos recebem `AGUARDANDO_UTILIZACAO` na migração.

### 1.3 Responsabilidades envolvidas

| Responsabilidade | Quem assume |
|---|---|
| Receber as requisições (resgatar, confirmar uso, cancelar) | `TransacaoController` |
| Coordenar o caso de uso: buscar entidades, abrir a transação, chamar notificações | `ResgateService` |
| Saber em que situação o resgate está e expor as operações | `ResgateVantagem` (Context) |
| Decidir se uma transição é permitida e executar suas ações | cada `ConcreteState` |
| Devolver ou debitar moedas | `Conta` (já existente: `creditar` / `debitar`) |
| Disparar a expiração por tempo | `ResgateExpiracaoScheduler` (novo, igual ao `CreditoSemestralScheduler` existente) |
| Avisar aluno e empresa | `NotificacaoService` (existente, com novos métodos) |

### 1.4 Justificativa (GRASP + GoF)

- **Polimorfismo (GRASP):** o comportamento que varia conforme o tipo (aqui, o estado) é atribuído aos próprios tipos, por meio de métodos polimórficos, em vez de testes condicionais. É a base do State.
- **Especialista na Informação (GRASP):** cada estado conhece as próprias regras (só `AguardandoUtilizacao` sabe confirmar ou expirar). Isso segue o modelo de domínio rico já adotado (`Conta.debitar()` impede saldo negativo).
- **Alta Coesão:** cada classe de estado trata apenas de uma situação. O `ResgateService` deixa de conter regras de transição e só coordena.
- **Variações Protegidas / Aberto-Fechado:** um novo estado exige uma nova classe e uma nova constante na enum, sem alterar os estados existentes nem o serviço.
- **Baixo Acoplamento:** controllers e serviços dependem só de `ResgateVantagem`, nunca das classes concretas de estado.
- **Segurança das regras:** transições inválidas (ex.: *Confirmado → Solicitado*, cancelar um resgate expirado) são recusadas **por construção**, porque `EstadoResgateBase` lança `TransicaoInvalidaException` em tudo o que o estado não sobrescreve. O `GlobalExceptionHandler` já existente converte essa exceção em HTTP 422.

**Alternativas descartadas:**
- *Enum com `switch`*: mais simples, mas reproduz as condicionais que o enunciado quer evitar.
- *Máquina de estados de framework (Spring Statemachine)*: excesso de infraestrutura para cinco estados e ofusca o padrão que se quer demonstrar.

### 1.5 Integração com a arquitetura existente

- **model:** `ResgateVantagem` ganha `situacao`, `validoAte` e os métodos de transição. Novo subpacote `model.resgate` com `EstadoResgate`, `SituacaoResgate`, a classe base e os 5 estados.
- **service:** `ResgateService` ganha `confirmarUtilizacao(codigo, empresaId)`, `cancelar(id, motivo)` e `expirarVencidos()`. O `resgatarVantagem` atual passa a terminar com `resgate.cupomGerado(prazo)`. O prazo vem de configuração (`moeda.cupom.validade-dias`, preparado para o componente centralizado da funcionalidade 2.1).
- **controller:** novos endpoints `POST /api/cupons/{codigo}/confirmacao` e `GET /api/cupons` (perfil EMPRESA, apenas para as próprias vantagens), `GET /api/transacoes/resgates` e `POST /api/transacoes/resgates/{id}/cancelamento` (perfil ALUNO, apenas para os próprios resgates). O `TransacaoDTO` passa a expor `situacao` e `validoAte`.
- **persistência:** migração Flyway `V4`, sem alterar as anteriores. A herança `SINGLE_TABLE` de `Transacao` é mantida (as colunas novas ficam nulas para os outros tipos).
- **front-end:** tela "Meus resgates" (aluno) com a situação e o botão de cancelar; tela "Confirmar cupom" (empresa).

### 1.6 Diagramas

**Diagrama de Estados — `ResgateVantagem`**

![Diagrama de estados do resgate](diagrama-estados-resgate.png)

Eventos e condições principais:

| De | Evento [condição] / ação | Para |
|---|---|---|
| (início) | `solicitarResgate` [vantagem ativa e saldo ≥ custo] / debita moedas | Solicitado |
| Solicitado | `cupomGerado` / notifica aluno e empresa | Aguardando utilização |
| Solicitado | `falhaNaGeracao` | Cancelado (devolve moedas) |
| Aguardando utilização | `confirmarUtilizacao(codigo)` [empresa dona e dentro do prazo] | Confirmado |
| Aguardando utilização | `cancelar(motivo)` [pedido do aluno ou estorno administrativo] / devolve moedas | Cancelado |
| Aguardando utilização | `when(agora > validoAte)` (verificação diária) | Expirado |
| Confirmado, Cancelado, Expirado | qualquer evento | *recusado* (estados finais) |

**Diagrama de Visão Geral — ciclo de vida do resgate**

![Visão geral do resgate](visao-geral-resgate.png)

O fluxo principal (solicitar → gerar cupom → notificar) termina em uma bifurcação com os três caminhos alternativos que encerram o ciclo: a **empresa confirma** o uso, o **aluno cancela** ou o **agendador expira** o cupom. Em todos eles a decisão é do objeto de estado.

---

## 2. Funcionalidade 2.6 — Histórico e reversão de operações

### 2.1 Problema identificado

Hoje as operações de envio (`MoedaService.enviarMoedas`) e resgate (`ResgateService.resgatarVantagem`) são **chamadas de método diretas** feitas pelo controller: a operação existe apenas enquanto o método executa. Por isso não é possível:

- registrar **quem pediu o quê e quando**, inclusive operações que falharam;
- deixar uma operação **pendente** (ex.: envio agendado) e **cancelá-la** antes de efetivar;
- **estornar** uma operação efetivada de forma genérica, já que cada tipo tem uma reversão diferente (devolver ao professor ou devolver ao aluno e cancelar o cupom);
- consultar um **histórico** uniforme de operações.

Além disso, o estorno **não pode apagar** a transação original: deve gerar uma operação compensatória ligada a ela. Esse é o **desafio de projeto**: *encapsular as operações de negócio de modo que possam ser registradas, executadas e administradas independentemente de quem as solicita*.

### 2.2 Padrão escolhido: **Command (GoF)**

Cada operação de negócio vira um **objeto comando** com tudo o que é necessário para executá-la e para saber se pode ser revertida. Um executor único (o *Invoker*) recebe qualquer comando, registra-o no histórico, executa, cancela ou estorna, sem conhecer o tipo concreto.

| Papel do padrão | Classe no sistema |
|---|---|
| Command | `OperacaoCommand` (`executar()`, `validarEstorno()`, `compensar(motivo)`) |
| ConcreteCommand | `EnviarMoedasCommand`, `ResgatarVantagemCommand`, `EstornoCommand` |
| Invoker | `ExecutorOperacoes` |
| Receiver | `MoedaService`, `ResgateService`, `Conta` (código já existente) |
| Client | `OperacaoService` (chamado por `TransacaoController` e `OperacaoController`: monta o registro da operação a partir da requisição) |
| Histórico | `RegistroOperacao` (entidade) com `StatusOperacao` e `TipoOperacao` |

```java
public interface OperacaoCommand {
    Transacao executar();                       // efetiva a operação nos receivers
    void validarEstorno();                      // regra de estorno específica do tipo (lança exceção)
    Transacao compensar(String motivo);         // operação compensatória
    TipoOperacao getTipo();
}

@Service
public class ExecutorOperacoes {
    @Transactional
    public RegistroOperacao efetivar(Long registroId) {
        RegistroOperacao registro = ...;            // Pendente
        OperacaoCommand comando = fabrica.reconstruir(registro);
        registro.iniciar();                         // Em execução
        try {
            registro.efetivar(comando.executar());  // Efetivada
        } catch (RegraNegocioException e) {
            registro.falhar(e.getMessage());        // Falhou (gravado em transação própria)
        }
        return registro;
    }

    @Transactional
    public RegistroOperacao estornar(Long registroId, String motivo, Usuario admin) {
        RegistroOperacao original = ...;            // deve estar Efetivada
        OperacaoCommand comando = fabrica.reconstruir(original);
        comando.validarEstorno();                    // recusa antes de registrar qualquer coisa
        RegistroOperacao estorno = repository.save(RegistroOperacao.estorno(original, admin, motivo));
        efetivar(estorno.getId());
        original.marcarEstornada(estorno);          // original preservada, apenas referenciada
        return estorno;
    }
}
```

**Estorno como operação compensatória:** `EstornoCommand.executar()` cria uma nova `Transacao` do subtipo `Estorno` (discriminador `ESTORNO`), em sentido inverso e com `transacao_original_id` apontando para a original. Nada é apagado. O extrato passa a mostrar as duas linhas, e o `RegistroOperacao` original fica `ESTORNADA`, com referência ao registro do estorno.

| Comando | Regra de `validarEstorno()` | Efeito do estorno |
|---|---|---|
| `EnviarMoedasCommand` | o aluno ainda tem saldo ≥ valor | debita o aluno e credita o professor |
| `ResgatarVantagemCommand` | o resgate está em *Aguardando utilização* | `resgate.cancelar()` (State, seção 1), que devolve as moedas ao aluno |
| `EstornoCommand` | sempre `false` | não se estorna um estorno |

### 2.3 Responsabilidades envolvidas

| Responsabilidade | Quem assume |
|---|---|
| Traduzir a requisição em um registro de operação | `OperacaoService` (Client), chamado pelos controllers |
| Registrar, efetivar, cancelar, estornar e consultar operações | `ExecutorOperacoes` (Invoker) |
| Conhecer os parâmetros e a regra de reversão de cada operação | cada `ConcreteCommand` |
| Guardar o histórico e o estado da operação | `RegistroOperacao` |
| Executar a regra de negócio de fato (saldo, instituição, cupom) | `MoedaService`, `ResgateService`, `Conta` (Receivers, sem mudança de regra) |
| Efetivar operações agendadas | agendador (`@Scheduled`), chamando `executor.efetivar` |
| Autorizar o estorno | perfil novo `ADMINISTRADOR` em `SegurancaConfig` |

### 2.4 Justificativa (GRASP + GoF)

- **Indireção (GRASP):** o `ExecutorOperacoes` se coloca entre quem pede (controller, agendador, administrador) e quem executa (services), desacoplando os dois lados. É exatamente o que o enunciado pede: operações *independentes de quem as solicita ou executa*.
- **Invenção Pura (Pure Fabrication):** `ExecutorOperacoes` e os comandos não são conceitos do domínio. São classes inventadas para obter alta coesão e reúso (histórico, transação e tratamento de falha em um único lugar).
- **Polimorfismo:** executar, verificar se pode estornar e criar o estorno variam por tipo de operação e ficam em métodos polimórficos, não em `if (tipo == ENVIO)`.
- **Controlador (GRASP):** o `TransacaoController` continua sendo o ponto de entrada do sistema, mas delega o trabalho ao executor.
- **Criador (GRASP):** o comando original sabe gerar a própria compensação (`compensar`), e o `EstornoCommand` a encapsula, pois conhece os dados necessários para revertê-lo.
- **Baixo Acoplamento / Variações Protegidas:** uma nova operação (ex.: transferência entre alunos) entra como mais uma classe `OperacaoCommand`, sem alterar o executor, o histórico nem a tela de administração.
- **Auditoria e integridade financeira:** como toda operação passa pelo executor, o registro é garantido, inclusive das falhas. O estorno compensatório preserva o histórico contábil.

**Alternativas descartadas:**
- *Auditoria por triggers/Envers*: registra as mudanças nas tabelas, mas não modela a operação, não permite cancelar pendentes e não sabe reverter.
- *Apagar ou editar a transação*: viola a exigência de preservar o histórico financeiro.
- *Memento*: guardaria fotos do saldo para restaurar, o que desfaria também as operações posteriores à original. O estorno precisa ser uma nova movimentação.

### 2.5 Integração com a arquitetura existente

- **service:** novo subpacote `service.operacao` (`OperacaoCommand`, comandos concretos, `ExecutorOperacoes` e a fábrica que reconstrói o comando a partir do registro). `MoedaService` e `ResgateService` **não mudam de regra**: os comandos os chamam como receivers.
- **model:** nova entidade `RegistroOperacao` (tabela `registro_operacao`), as enums `StatusOperacao` e `TipoOperacao`, e o subtipo `Estorno` de `Transacao` (mesma tabela `transacao`, discriminador `ESTORNO`, coluna `transacao_original_id`). Novo valor `ADMINISTRADOR` em `Perfil`.
- **controller:** `POST /envios` e `POST /resgates/{id}` passam a criar comandos e chamar o executor, mantendo o contrato atual da API. Novos endpoints: `GET /api/operacoes`, `POST /api/operacoes/{id}/cancelamento` e `POST /api/operacoes/{id}/estorno` (apenas ADMINISTRADOR).
- **persistência:** a mesma migração `V4__ciclo_vida_resgate_e_historico_operacoes.sql`.
- **concorrência:** o bloqueio otimista já existente em `Conta.versao` continua protegendo o saldo durante execuções e estornos simultâneos.

### 2.6 Diagramas

**Diagrama de Estados — `RegistroOperacao`**

![Diagrama de estados da operação](diagrama-estados-operacao.png)

| De | Evento [condição] / ação | Para |
|---|---|---|
| (início) | `registrar(comando)` / grava solicitante, tipo e parâmetros | Pendente |
| Pendente | `cancelar()` [solicitante ou administrador] | Cancelada |
| Pendente | `efetivar()` [data de efetivação atingida] | Em execução |
| Em execução | sucesso / commit | Efetivada |
| Em execução | `RegraNegocioException` / rollback | Falhou |
| Efetivada | `estornar(motivo)` [ADMINISTRADOR e `validarEstorno()` sem erro] / executa `EstornoCommand` | Estornada |

**Diagrama de Visão Geral — registro, cancelamento e estorno**

![Visão geral das operações](visao-geral-operacao.png)

O fluxo cobre o caminho principal (registrar → executar → efetivar) e os alternativos: **cancelamento de pendente** (agendada e ainda não efetivada), **falha de regra** (rollback e status *Falhou*), **estorno recusado** (regra não atendida) e **estorno efetivado**, que gera a transação compensatória e, se a original for um resgate, aciona o State da funcionalidade 2.3.

---

## 3. Visão integrada dos padrões

![Diagrama de classes planejado](diagrama-classes-padroes.png)

Classes em verde são novas e em amarelo são alteradas. As demais já existem no código. Os dois padrões se encontram em um único ponto: o `EstornoCommand` de um resgate chama `ResgateVantagem.cancelar()`, e quem decide se esse cancelamento é permitido é o estado atual do resgate. Assim, a regra "só se estorna um resgate ainda não utilizado" existe em **um único lugar**.

## 4. Observação sobre o enunciado

O enunciado diz em um trecho "escolher 2 das opções" e em outro "três funcionalidades". Seguimos a descrição da entrega Lab05S01, que pede **duas**. A seção 3.1 fala em "padrões GRASP" e a seção 2 em "padrão GoF". Por isso cada funcionalidade indica o padrão GoF adotado e os princípios GRASP que o justificam.

## 5. Implementação (Release 3)

As duas funcionalidades foram implementadas conforme este projeto. O diagrama de classes da seção 3 já reflete o código.

| Elemento | Onde está |
|---|---|
| State: Context | `backend/.../model/ResgateVantagem.java` |
| State: estados | `backend/.../model/resgate/` (`EstadoResgate`, `EstadoResgateBase`, `Solicitado`, `AguardandoUtilizacao`, `Confirmado`, `Cancelado`, `Expirado`, `SituacaoResgate`) |
| Command: interface e comandos | `backend/.../service/operacao/` (`OperacaoCommand`, `EnviarMoedasCommand`, `ResgatarVantagemCommand`, `EstornoCommand`, `FabricaComandos`) |
| Command: Invoker e Client | `ExecutorOperacoes`, `OperacaoService` (mesmo pacote) |
| Histórico e estorno | `model/RegistroOperacao.java`, `model/Estorno.java`, `service/EstornoService.java` |
| Eventos temporais | `service/ResgateExpiracaoScheduler.java` (cupons vencidos), `service/operacao/OperacaoAgendadaScheduler.java` (envios agendados) |
| API | `CupomController`, `OperacaoController`, novas rotas em `TransacaoController` (ver seção 11 do README principal) |
| Banco | `db/migration/V4__ciclo_vida_resgate_e_historico_operacoes.sql` |
| Telas | `frontend/src/pages/resgates/MeusResgates.jsx`, `pages/cupons/Cupons.jsx`, `pages/operacoes/Operacoes.jsx`, agendamento em `pages/moedas/EnvioMoedasForm.jsx` |
| Testes | `CicloVidaResgateTest`, `CicloVidaResgateControllerTest`, `OperacaoControllerTest`, `ExecutorOperacoesTransacaoTest` |

**Decisões tomadas na implementação:**
- **Devolução de moedas:** o estado `Cancelado` não mexe no saldo diretamente. A devolução é feita pelo `EstornoService`, que grava uma transação `ESTORNO`. Assim, o cancelamento pelo aluno e o estorno administrativo de um resgate usam o mesmo caminho e aparecem no extrato.
- **Transações do executor:** o `ExecutorOperacoes` usa uma transação por etapa (`TransactionTemplate`). Quando o comando falha, as movimentações são desfeitas, mas o registro da falha fica gravado no histórico.
- **Concorrência:** `RegistroOperacao` tem bloqueio otimista (`versao`), para que o agendador não efetive uma operação que o usuário acabou de cancelar. O saldo continua protegido pelo bloqueio otimista da `Conta`.
- **Envio agendado:** é a forma de uma operação ficar *Pendente* e poder ser cancelada antes da efetivação, como pede o enunciado.
- **Perfil `ADMINISTRADOR`:** criado para os estornos administrativos (login inicial `admin@moedaestudantil.pucminas.br` / `admin123`).
