---
title: Sistema NF-e - Plano
aliases:
  - Plano Sistema NF-e
  - sistema_nfe
tags:
  - projeto/sistema-nfe
  - nfe
  - nfce
  - sefaz-rs
  - java
status: em-andamento
fase_atual: 4 - Multiempresa e web
atualizado: 2026-11-30
repositorio: https://github.com/Matheus2703/sistema_nfe
branch: main
---

# Sistema NF-e: plano completo

Emissor próprio de **NF-e (modelo 55)** e **NFC-e (modelo 65)** para a **Sefaz RS**, feito do zero em Java,
multiempresa, com interface web. Começa em **homologação**.

> [!abstract] Resumo
> - **Linguagem:** Java 21 (Maven multi-módulo, monólito modular)
> - **Emitentes:** várias empresas, todas do **Simples Nacional**
> - **Interface:** sistema web (Thymeleaf + HTMX)
> - **Volume no 1º ano:** até 20 empresas
> - **Prazo estimado:** 4 a 5 meses (1 dev Java experiente)
> - **Repositório:** [Matheus2703/sistema_nfe](https://github.com/Matheus2703/sistema_nfe), branch `main`

---

## Situação atual

> [!info] Fase 4 em andamento (30/11/2026): base da aplicação web (4a)
> Módulo `app` (Spring Boot 4.2, Thymeleaf + htmx 2, PostgreSQL 17 com Flyway):
> - login, usuários e empresas, com isolamento entre empresas;
> - cofre de certificados cifrado (envelope AES-256-GCM, chave mestra fora do banco);
> - painel com teste de comunicação com a Sefaz usando o certificado da empresa.
>
> Os próximos passos são 4b (cadastros: produtos, clientes, naturezas, séries) e 4c (emissão pela web; marco:
> duas empresas emitindo isoladas). A Fase 3 segue aguardando o contador e o teste de e-mail real.

> [!info] Fase 3 (30/11/2026): DANFE e e-mail prontos, falta a validação
> O módulo `dfe-danfe` gera o DANFE retrato A4 a partir do `nfeProc`:
> - leiaute do MOC, com canhoto, código de barras Code128 da chave e várias folhas;
> - "SEM VALOR FISCAL" em homologação e "CANCELADA" quando há o evento de cancelamento.
>
> O módulo também envia o XML e o PDF por e-mail (SMTP). Já foi gerado o DANFE da nota de teste da Fase 1
> (`notas\<chave>-danfe.pdf`). Código testado: 205 testes passando; um deles lê o código de barras renderizado
> com um leitor de verdade (ZXing). Faltam:
> - enviar um e-mail real (precisa dos dados de SMTP);
> - o marco: **DANFE aprovado pelo contador**.

> [!success] Fase 2 concluída em 30/11/2026: carta de correção, cancelamento e inutilização
> Na homologação real da Sefaz RS, todos na primeira tentativa, usando a nota de teste da Fase 1
> (chave `43261129087696000117550010000000011140658711`):
> - **CC-e nº 1: cStat 135**, "Evento registrado e vinculado a NF-e", protocolo `143260001912333`;
> - **cancelamento: cStat 135**, protocolo `143260001912336`; a consulta da nota passou a responder
>   **101, "Cancelamento de NF-e homologado"**;
> - **inutilização** da série 1, nº 2: **cStat 102**, protocolo `143260001912341`.
>
> Também testados de verdade: reenviar o mesmo cancelamento (a Sefaz responde 573, duplicidade, e o sistema
> recupera o evento registrado pela consulta da nota, com o mesmo protocolo) e repetir a mesma inutilização
> (pedido idêntico, a Sefaz responde 563). Código testado: 194 testes passando, mais 1 que só roda com o
> certificado real. Próxima: **Fase 3**, DANFE.

### Teste real da Fase 2 (30/11/2026)

| # | Comando | Resultado |
|---|---|---|
| 1 | `cce --xml notas\<chave>-procNFe.xml --correcao "..."` | ✅ **135**, protocolo `143260001912333`, `procEventoNFe` gravado |
| 2 | `cancelar --xml notas\<chave>-procNFe.xml --justificativa "..."` | ✅ **135**, protocolo `143260001912336`, `procEventoNFe` gravado |
| 3 | `evento --xml notas\<chave>-evento-110111-01.xml` (reenvio) | ✅ 573 recuperado pela consulta: registrado, mesmo protocolo |
| 4 | `consultar --chave <chave>` | ✅ **101**, cancelamento homologado |
| 5 | `inutilizar --serie 1 --inicio 2 --fim 2 --justificativa "..."` | ✅ **102**, protocolo `143260001912341`, `ProcInutNFe` gravado |
| 6 | O mesmo `inutilizar` de novo | ✅ pedido idêntico; 563, faixa já inutilizada |

> [!success] Fase 1 concluída em 30/11/2026: primeira NF-e autorizada
> A homologação real da Sefaz RS autorizou a NF-e série 1, número 1 na primeira tentativa:
> **cStat 100, "Autorizado o uso da NF-e"**, protocolo `143260001912014` (30/11/2026 12:09:17),
> chave `43261129087696000117550010000000011140658711`. O `nfeProc` foi gravado com o `digVal` igual ao
> `DigestValue` da assinatura, e a consulta pela chave (`consultar`) confirmou o 100. Código testado
> (167 testes passando, mais 1 que só roda com o certificado real). Próxima: **Fase 2**, cancelamento e
> carta de correção, usando esta nota.

### Teste real da Fase 1 (30/11/2026)

| # | Passo | Resultado |
|---|---|---|
| 1 | Senha do `.pfx` em `NFE_PFX_SENHA` com `setx` | Recusada: no PowerShell com aspas duplas o `$` da senha é expandido; no `cmd`, `setx X 'senha'` grava as aspas simples junto. Regravada sem aspas extras |
| 2 | `status` | ✅ cStat 107 |
| 3 | `emitir --nota nota-teste.properties --numero 1` | ✅ **cStat 100**, protocolo `143260001912014`, `nfeProc` gravado em `notas\` |
| 4 | `consultar --chave ...` | ✅ cStat 100, mesmo protocolo |

> [!success] Fase 0 concluída em 27/11/2026
> A homologação real da Sefaz RS respondeu **cStat 107** ("Servico em Operacao", tMed 1 s), com
> TLS 1.2 e o certificado e-CNPJ A1 da empresa. Código testado (30 testes passando, mais 1 que só
> roda com o certificado real). Próxima: **Fase 1**, primeira NF-e autorizada.

### Histórico do teste real (no notebook, Windows)

| # | Tentativa | Resultado | O que foi feito |
|---|---|---|---|
| 1 | Rodar `dfe-cli.jar` | "Unable to access jarfile" | O `.jar` é gerado na compilação; adicionado o Maven Wrapper (`mvnw.cmd`) |
| 2 | 1º certificado | Lido certo, mas **vencido** (06/01/2026) | Adicionado aviso de certificado vencido |
| 2 | Conexão TLS | Java não confiava no servidor da Sefaz | Criado o comando `truststore` (cadeia ICP-Brasil) |
| 3 | Truststore | ✅ 186 certificados ICP-Brasil gravados em `icpbrasil.p12` | — |
| 3 | 2º certificado | ✅ válido até 16/09/2027 | — |
| 3 | Status | Conexão aberta, mas a Sefaz respondeu **HTTP 403** | TLS 1.2 fixo, cadeia completada, motivo do 403 exibido |
| 4 | Diagnóstico do 403 (`openssl`, sem certificado) | A Sefaz RS **não aceita TLS 1.3** e pede o certificado do cliente **no handshake**, anunciando só as raízes aceitas | Reproduzido em teste: com `.pfx` só com o certificado da empresa, o Java não envia nada. Criado o gerente de chaves que sempre envia o certificado |
| 5 | Status com a correção | ✅ **cStat 107, Servico em Operacao** (TLS 1.2; cadeia de 3 certificados: AC SAFEWEB RFB v5 → AC Secretaria da Receita Federal do Brasil v4 → Raiz Brasileira v5) | Marco da fase 0 atingido |

> [!info] Causa do HTTP 403 (diagnosticada e resolvida em 27/11/2026)
> - A homologação da Sefaz RS **não aceita TLS 1.3** (derruba a conexão). O Java já negociava
>   TLS 1.2, então fixar o TLS 1.2 não mudava nada. A hipótese anterior (pedido de certificado
>   depois do handshake, em TLS 1.3) estava errada.
> - O servidor pede o certificado do cliente **no próprio handshake** e envia a lista de ACs que
>   aceita: 61 no total; da ICP-Brasil, só as **raízes v2, v5, v10 e v12**.
> - O gerente de chaves padrão do Java (`SunX509`) só envia o certificado se algum certificado da
>   cadeia foi emitido por uma AC dessa lista. Um `.pfx` com só o certificado da empresa (emitido
>   por uma AC intermediária) não passa no filtro: o Java **não envia nada** e o IIS responde 403.7.
> - Correção: o `ContextoTls` usa um gerente de chaves próprio (`CertificadoDaEmpresa`) que
>   **sempre** envia o certificado da empresa, com a cadeia completada pela truststore. Um teste
>   novo sobe uma Sefaz falsa que anuncia só a raiz; ele falhava antes da correção.
> - Se ainda vier 403, o motivo é outro (certificado revogado, empresa sem acesso à homologação).
>   O comando `status` agora imprime a "Cadeia enviada"; para ver o handshake, rode com
>   `java -Djavax.net.debug=ssl:handshake -jar ...` e procure `Produced client Certificate handshake message`
>   (`<empty list>` = nenhum certificado enviado).

### Próximo passo

- [x] Atualizar a pasta do projeto (`$HOME\Desktop\sistema_nfe`, clone da branch `fase-0-fundacao`)
- [x] Compilar com `.\mvnw.cmd -q package -DskipTests`
- [x] Rodar `status` com o certificado válido e conferir **cStat 107**
- [x] Pull request da `fase-0-fundacao` para `main` ([PR #1](https://github.com/Matheus2703/sistema_nfe/pull/1), mergeado em 27/11/2026)
- [x] Iniciar a **Fase 1** (primeira NF-e autorizada): chave de acesso pronta ([PR #2](https://github.com/Matheus2703/sistema_nfe/pull/2), mergeado em 27/11/2026)
- [x] Fase 1: NF-e mínima, assinatura XMLDSig e validação contra o `enviNFe` ([PR #3](https://github.com/Matheus2703/sistema_nfe/pull/3), mergeado em 27/11/2026)
- [x] Fase 1: autorização síncrona, `nfeProc` e consulta protocolo (código e testes com Sefaz falsa, 30/11/2026)
- [x] Fase 1: comandos `emitir` e `consultar` no `dfe-cli` (30/11/2026)
- [x] Fase 1: marco **cStat 100** na homologação real (30/11/2026, protocolo `143260001912014`)
- [x] Merge do [PR #6](https://github.com/Matheus2703/sistema_nfe/pull/6) (Fase 1, mergeado em 30/11/2026)
- [x] Fase 2: cancelamento, CC-e e inutilização, com marco na homologação real (30/11/2026)
- [x] Merge do [PR #7](https://github.com/Matheus2703/sistema_nfe/pull/7) (Fase 2, mergeado em 30/11/2026) e início da **Fase 3** (DANFE)
- [x] Fase 3: DANFE A4 em PDF e envio por e-mail (código e testes, 30/11/2026)
- [ ] Fase 3: e-mail real com o XML e o DANFE (configurar `NFE_SMTP_*`)
- [ ] Fase 3: marco, **DANFE aprovado pelo contador**
- [x] Merge do [PR #8](https://github.com/Matheus2703/sistema_nfe/pull/8) (Fase 3, mergeado em 30/11/2026) e início da **Fase 4**
- [x] Fase 4a: base da aplicação web (login, usuários, empresas, isolamento, cofre de certificados, painel)
- [ ] Fase 4b: cadastros (produtos, clientes, naturezas de operação, séries com numeração travada)
- [ ] Fase 4c: emissão pela web; marco **duas empresas emitindo isoladas**

---

## Arquitetura

```mermaid
graph TD
    N[Navegador<br/>Thymeleaf + HTMX] -->|HTTPS| APP
    subgraph APP[Aplicação Spring Boot]
        WEB[Web / autenticação] --> CAD[Cadastros]
        CAD --> FIS[Motor fiscal<br/>Simples Nacional]
        FIS --> CORE
        subgraph CORE[dfe-core - Java puro]
            X[Montagem XML JAXB] --> CH[Chave de acesso]
            CH --> AS[Assinatura XMLDSig]
            AS --> VX[Validação XSD]
            VX --> SOAP[Cliente SOAP<br/>TLS mútuo por CNPJ]
            SOAP --> PROT[Protocolo / nfeProc]
            PROT --> EV[Eventos]
            PROT --> DANFE[DANFE]
        end
        FILA[Fila de emissão] --- CORE
        COFRE[Cofre de certificados] --- CORE
    end
    APP --> PG[(PostgreSQL)]
    APP --> ARQ[(XML: S3/MinIO ou disco)]
    SOAP --> SEFAZ[Sefaz RS / SVRS]
    SOAP --> AN[Ambiente Nacional]
```

### Módulos

| Módulo | Situação | Responsabilidade |
|---|---|---|
| `dfe-core` | ✅ criado | Schemas JAXB, certificado A1, TLS mútuo, SOAP, validação XSD, serviços Sefaz |
| `dfe-cli` | ✅ criado | Linha de comando para testes (`certificado`, `truststore`, `status`, `emitir`, `consultar`, `cce`, `cancelar`, `evento`, `inutilizar`) |
| `dfe-danfe` | ✅ criado | PDF do DANFE (A4) e envio da nota por e-mail; DANFE NFC-e (80 mm) na fase 6 |
| `fiscal` | fase 5 | Motor de cálculo do Simples Nacional |
| `app` | 🟡 4a criado | Web, autenticação, multiempresa, cofre de certificados, painel; cadastros (4b), emissão (4c), fila (fase 7) |

### O que já existe no `dfe-core`

| Pacote | Classes |
|---|---|
| `comum` | `Ambiente`, `UF`, `ModeloDocumento`, `FormaEmissao` (`tpEmis`) |
| `nfe` | `ChaveAcesso` (44 caracteres, DV módulo 11 com CNPJ alfanumérico, `cNF` aleatório, `Id` da `infNFe`), `MontadorNFe` (NF-e mínima a partir de `DadosNFe`: `Emitente`, `Destinatario`, `ItemNFe`, `Pagamento`), `NFeAssinada`, `LoteNFe` (`enviNFe` síncrono validado no XSD), `ProtocoloNFe` (`protNFe` de qualquer retorno), `NFeProcessada` (`nfeProc` validado no XSD), `NFeComProtocolo` (lê um `nfeProc` gravado), `PedidoInutilizacao` (`inutNFe` assinado e `ProcInutNFe`) |
| `evento` | `TipoEvento` (cancelamento 110111, CC-e 110110, com o schema de cada um), `EventoNFe` (`evento` assinado, `Id` = `ID` + tipo + chave + sequência), `RetornoEvento` (`retEvento`), `EventoProcessado` (`procEventoNFe` validado no XSD) |
| `assinatura` | `AssinadorXml` (XMLDSig enveloped, C14N, RSA-SHA1, `Reference URI="#Id"`, só o `X509Certificate` no `KeyInfo`) |
| `certificado` | `CertificadoA1` (CNPJ pelo OID ICP-Brasil 2.16.76.1.3.3, validade), `TruststoreIcpBrasil` |
| `xml` | `Xml` (sem prefixos de namespace, leitura protegida contra XXE), `ValidadorXsd` |
| `ws` | `CatalogoWebServices`, `ContextoTls`, `EnvelopeSoap`, `ClienteSefaz`, `ServicoSefaz` |
| `servico` | `ConsultaStatusServico`, `AutorizacaoNFe` (`NFeAutorizacao4`), `ConsultaProtocolo` (`NFeConsultaProtocolo4`), `EmissaoNFe` (fluxo completo: envio, duplicidade 204, lote 103 e timeout resolvidos pela consulta da chave), `RecepcaoEvento` (`NFeRecepcaoEvento4`), `RegistroEvento` (fluxo do evento: duplicidade 573 e timeout resolvidos pelos eventos que a consulta protocolo devolve), `InutilizacaoNumeracao` (`NFeInutilizacao4`) e os retornos de cada um |
| gerado | `br.inf.portalfiscal.nfe.*` a partir dos XSD **PL_010h** (já com IBS/CBS); `br.inf.portalfiscal.nfe.conssit.*` para a consulta protocolo, à parte porque o `leiauteConsSitNFe` redefine `TProtNFe` e `TVerNFe` |

---

## Fases

| Fase | Entrega | Marco | Estimativa | Status |
|---|---|---|---|---|
| **0. Fundação** | Maven, XSD → JAXB, certificado, TLS mútuo, SOAP | `NfeStatusServico4` responde **107** | 1 semana | ✅ 107 em 27/11/2026 |
| **1. Núcleo NF-e** | XML mínimo (CSOSN 102), chave de acesso, assinatura, autorização síncrona, `nfeProc`, consulta protocolo | **Primeira NF-e autorizada (100)** | 2–3 semanas | ✅ 100 em 30/11/2026 |
| **2. Eventos** | Cancelamento (110111), CC-e (110110), inutilização | Cancelar e corrigir nota de teste | 1 semana | ✅ 135/135/102 em 30/11/2026 |
| **3. DANFE** | PDF A4 conforme MOC, e-mail com XML + PDF | DANFE aprovado pelo contador | 1–2 semanas | 🟡 pronto, aguardando o contador |
| **4. Multiempresa e web** | Empresas, usuários, cofre de certificados, produtos, clientes, naturezas, séries, painel | Duas empresas emitindo isoladas | 2–3 semanas | 🟡 4a pronta |
| **5. Motor fiscal Simples** | CSOSN 101/102/103/201/202/500/900, ST, DIFAL, IBS/CBS | Casos validados pelo contador | 2 semanas | ⚪ |
| **6. NFC-e** | CSC, QR Code, DANFE 80 mm, contingência offline | Primeira NFC-e autorizada | 2 semanas | ⚪ |
| **7. Robustez** | Fila, novas tentativas, contingência SVC, alertas, monitoramento | Queda simulada sem perder nota | 1 semana | ⚪ |
| **8. Notas recebidas** | `NFeDistribuicaoDFe` + manifestação do destinatário | Download automático por CNPJ | 1–2 semanas | ⚪ |
| **9. Produção** | Credenciamento, segurança, backup 5 anos, LGPD, `tpAmb=1` | Primeira nota real | 1–2 semanas | ⚪ |

### Fase 0: checklist

- [x] Projeto Maven multi-módulo (Java 21) + Maven Wrapper
- [x] Classes Java geradas dos XSD oficiais (PL_010h, com IBS/CBS)
- [x] Leitura do certificado A1: titular, CNPJ, emissor, validade, aviso de vencido
- [x] TLS mútuo com um certificado por empresa (TLS 1.2)
- [x] Certificado da empresa sempre enviado no handshake, sem depender da lista de ACs que a Sefaz anuncia
- [x] Truststore ICP-Brasil gerada pelo programa (`truststore --zip ACcompactado.zip`)
- [x] Cadeia do certificado completada com as ACs da truststore (e impressa pelo `status`)
- [x] Envelope SOAP 1.2, leitura do retorno e do SOAP Fault
- [x] XML sem prefixos (`ns2:`) e validação XSD antes de enviar
- [x] Endereços do RS (NF-e e NFC-e, homologação e produção) conferidos com o Portal Nacional
- [x] Consulta de status + teste com "Sefaz falsa" local exigindo certificado do cliente
- [x] Teste com Sefaz falsa que anuncia só a AC raiz, como a Sefaz RS
- [x] Testes: 30 passando, mais 1 que só roda com o certificado real
- [x] **cStat 107 na homologação real da Sefaz RS** (27/11/2026)

### Fase 1: checklist

- [x] Gerar `chave de acesso` (44 dígitos, dígito verificador módulo 11): `ChaveAcesso` gera, valida, decompõe e devolve o `Id` da `infNFe`; aceita CNPJ alfanumérico; `cNF` sorteado fora da rejeição 897
- [x] Montar `<NFe>` mínima: emitente, destinatário, 1 item, CSOSN 102, pagamento, totais: `MontadorNFe` monta a partir de objetos simples (`DadosNFe`), com PIS/COFINS CST 99 zerados e sem transporte, e recusa antes do envio o que a Sefaz rejeitaria (CFOP que não combina com o destino, não contribuinte sem consumidor final, pagamentos que não fecham com o total)
- [x] Assinar `infNFe` (XMLDSig enveloped, C14N, RSA-SHA1, `Reference URI="#NFe{chave}"`): `AssinadorXml` (genérico, serve também para eventos) e `NFeAssinada`, que confere a raiz do CNPJ do certificado com a do emitente (rejeição 213)
- [x] Conferir a assinatura em teste: desde o JDK 17 o Java recusa *validar* assinaturas SHA-1 no modo seguro; desligar `org.jcp.xml.dsig.secureValidation` só nesse `DOMValidateContext` (assinar não é afetado). Conferida também dentro do lote; no JDK 25 o modo seguro recusa já na leitura (`MarshalException`)
- [x] Validar contra `enviNFe_v4.00.xsd`: `LoteNFe` monta o `<enviNFe>` (versão 4.00, `idLote`, `indSinc=1`) com os mesmos bytes da NF-e assinada e valida no schema
- [x] Enviar em `NFeAutorizacao4` síncrono (`indSinc=1`): `AutorizacaoNFe` escolhe o endereço pela UF e modelo da chave e pelo `tpAmb` da nota, lê o `retEnviNFe` (104 com protocolo, 103 com recibo, lote recusado sem protocolo) e confere que o protocolo é da nota enviada
- [x] Montar `nfeProc` (NFe + protNFe): `NFeProcessada` junta os bytes assinados da nota e o `protNFe` como veio, valida em `procNFe_v4.00.xsd` e recusa nota rejeitada ou protocolo de outra chave. Assinatura conferida dentro do `nfeProc`. Guardar fica para a fase 4 (banco/arquivo)
- [x] `NFeConsultaProtocolo4` para recuperar nota após timeout, lote assíncrono (103) ou rejeição 204: `ConsultaProtocolo` (`consSitNFe` validado no XSD; 100, 101 cancelada, 217 não consta)
- [x] Comando `emitir` no `dfe-cli`: lê a nota de um `.properties` ([modelo](nota-teste.exemplo.properties)), monta, assina, grava `notas/<chave>-nfe.xml` **antes** do envio, envia, resolve timeout/103/204 pela consulta e grava `notas/<chave>-procNFe.xml`. `emitir --xml` reenvia a mesma nota sem renumerar; `consultar --xml` recupera o `nfeProc` depois. Só homologação
- [x] O `nfeProc` só aceita protocolo cujo `digVal` é o `DigestValue` da assinatura da nota (protocolo de outra versão da nota é recusado)
- [x] Regras de homologação aplicadas automaticamente: com `tpAmb=2`, o nome do destinatário vira o texto exigido; o CNPJ do certificado é conferido com o do emitente. Se a IE está ativa no RS, só a Sefaz confere
- [x] Marco: **cStat 100, Autorizado o uso da NF-e** (30/11/2026, NF-e série 1 nº 1, protocolo `143260001912014`)

### Fase 2: checklist

- [x] Evento genérico assinado (`EventoNFe`): `infEvento` com `Id` = `ID` + `tpEvento` + chave + `nSeqEvento` (2 dígitos), `cOrgao` da UF da chave, CNPJ do emitente conferido com o do certificado, `dhEvento` com fuso; cada tipo validado no seu próprio schema (`eventoCancNFe`, `CCe`). Montado em DOM, sem JAXB, porque cada leiaute de evento redefine `TEvento`
- [x] Textos (`xJust`, `xCorrecao`) com espaços e quebras de linha juntados, tamanho conferido e caracteres fora do Latin-1 recusados antes do envio (o schema não aceita)
- [x] Cancelamento (110111): sequência 1, protocolo de autorização da nota, justificativa de 15 a 255 caracteres
- [x] Carta de correção (110110): sequência de 1 a 20 (o `cce` usa a seguinte às já gravadas), `xCondUso` fixo na forma sem acentos
- [x] `NFeRecepcaoEvento4` com lote `envEvento` validado no XSD; `procEventoNFe` com o evento assinado e o `retEvento` como veio
- [x] Duplicidade (573) e timeout: a consulta protocolo agora devolve os `procEventoNFe` da nota; o evento é encontrado pelo `Id` e conferido pelo conteúdo (outra CC-e com a mesma sequência vira `OUTRO_REGISTRADO`)
- [x] Inutilização (`NFeInutilizacao4`): `inutNFe` assinado, `ProcInutNFe` (o schema oficial usa P maiúsculo); o pedido não tem data, então repetir o comando gera o mesmo XML e é seguro
- [x] Comandos `cce`, `cancelar`, `evento` (reenvio ou recuperação de um evento já assinado) e `inutilizar` no `dfe-cli`, só homologação; o evento é gravado antes do envio e apagado se a Sefaz o recusar
- [x] Marco: **CC-e 135, cancelamento 135 (nota 101) e inutilização 102** na homologação real (30/11/2026)

### Fase 3: checklist (em andamento)

- [x] Módulo `dfe-danfe` com Apache PDFBox 3 (PDF em vetor, licença Apache), ZXing (Code128) e Angus Mail
- [x] Leitura do `nfeProc` por DOM (`LeitorNFeProc`): qualquer variante de ICMS (`ICMS00`...`ICMSSN900`), IPI, transporte, volumes, duplicatas, informações adicionais
- [x] DANFE retrato A4 (`GeradorDanfe`):
  - canhoto, quadro do emitente, quadro DANFE (entrada/saída, número, série, folha);
  - código de barras Code128 da chave, chave em grupos de 4 e protocolo;
  - destinatário, fatura/duplicatas, cálculo do imposto (18 totais) e transportador/volumes;
  - produtos (O/CSOSN no Simples), dados adicionais e reservado ao fisco
- [x] Produtos que não cabem na primeira folha continuam nas seguintes, com o cabeçalho repetido e "FOLHA n/total"; descrições longas quebram na coluna
- [x] "SEM VALOR FISCAL" (marca d'água e dados adicionais) em homologação; "CANCELADA" quando existe o `procEvento` de cancelamento ao lado do XML
- [x] Caracteres que a fonte padrão não desenha (ex.: travessão) viram `?` em vez de quebrar o PDF
- [x] Teste que renderiza o PDF e lê o código de barras com o leitor do ZXing: o resultado é a chave
- [x] E-mail (`EnvioNotaEmail`): XML (`<chave>-procNFe.xml`) e DANFE (`<chave>-danfe.pdf`) anexados, assunto com "[HOMOLOGAÇÃO]" quando for o caso; SMTP com STARTTLS obrigatório (ou SSL), senha só por variável de ambiente; testado com um SMTP falso local
- [x] Comandos `danfe` e `email` no `dfe-cli`
- [ ] Enviar um e-mail real
- [ ] Marco: **DANFE aprovado pelo contador** (mandar `notas\<chave>-danfe.pdf`)
- Limites conhecidos: as informações complementares cabem só no quadro da primeira folha (o excesso é cortado com "..."); DANFE paisagem e simplificado não foram feitos

### Fase 4: checklist (em andamento)

Dividida em três entregas: **4a** base, **4b** cadastros, **4c** emissão pela web.

- [x] 4a. Módulo `app`: Spring Boot 4.2 (o BOM do Boot fixa as versões de JUnit 6, JAXB, Angus Mail etc. em todos os módulos), Thymeleaf + htmx 2.0, PostgreSQL 17 com Flyway (`V1__base.sql`), `docker-compose.yml` para o banco local
- [x] 4a. Login por formulário, BCrypt, CSRF ligado (inclusive no htmx), sessão com troca de id no login
- [x] 4a. Usuários: o administrador gerencia usuários e empresas e acessa todas; os demais só as empresas vinculadas. O primeiro administrador vem de `NFE_ADMIN_SENHA`, e a senha nunca vai para o log
- [x] 4a. Isolamento entre empresas num ponto só (`ContextoEmpresa`): a empresa atual fica na sessão e o acesso é conferido no banco a cada requisição; a empresa de outro usuário dá 404, mesmo forçando a sessão
- [x] 4a. Cadastro de empresa com CNPJ validado (numérico ou alfanumérico) e campos normalizados para a NF-e
- [x] 4a. Cofre de certificados: o `.pfx` é aberto com a senha e o CNPJ conferido com o da empresa (vencido é recusado). Envelope AES-256-GCM: chave de dados por certificado, cifrada pela chave mestra (`NFE_CHAVE_MESTRA`, fora do banco), com a empresa no AAD (copiado para outra empresa, não abre). O certificado anterior fica inativo
- [x] 4a. Um `ClienteSefaz` por empresa em cache, refeito quando o certificado muda; painel com "Testar comunicação" (status da Sefaz pelo htmx)
- [x] 4a. Auditoria (empresa, usuário, ação, sem segredos) e últimas atividades no painel
- [x] 4a. Testes de integração com PostgreSQL de verdade (Testcontainers): login, permissões, isolamento, cadastros, cofre
- [ ] 4b. Produtos (NCM, CFOP padrão, unidade, preço), clientes (CPF/CNPJ, IE, endereço), naturezas de operação
- [ ] 4b. Séries e numeração com trava no banco por (empresa, modelo, série); número nunca reaproveitado
- [ ] 4c. Nota em rascunho pela tela, emissão (assina com o certificado do cofre, envia, consulta em caso de timeout), lista de notas, XML e DANFE para baixar, cancelamento e CC-e
- [ ] 4c. XML enviados e recebidos guardados (auditoria fiscal)
- [ ] Marco: **duas empresas emitindo isoladas** na homologação

---

## Decisões técnicas que evitam rejeição

> [!tip] Regras que o código já segue ou vai seguir
> - XML no namespace padrão, **sem prefixos** (`ns2:`) nem declarações sobrando
> - Assinatura só sobre `infNFe`, `Reference URI="#NFe{chave}"`, enveloped + C14N, RSA-SHA1; `Id` registrado como ID
> - Base64 da assinatura (`SignatureValue`, `X509Certificate`) sem quebras de linha: o JDK quebra a cada 76 caracteres com CR LF, que vira `&#13;` no XML. A NF-e entra no lote com os mesmos bytes que foram assinados
> - Chave de acesso: `cNF` sorteado com `SecureRandom`, nunca igual ao `nNF` nem às sequências vetadas pela NT 2019.001 (rejeição 897); no DV, cada caractere vale o código ASCII menos 48, então as letras do CNPJ alfanumérico valem de 17 (A) a 42 (Z) (NT Conjunta 2025.001)
> - Truststore com a cadeia ICP-Brasil (não vem no Java)
> - **TLS 1.2**: a Sefaz RS não aceita TLS 1.3 (derruba a conexão)
> - Certificado do cliente **sempre enviado** (gerente de chaves próprio): a Sefaz anuncia só as raízes ICP-Brasil e o padrão do Java deixaria de enviar um `.pfx` sem as ACs intermediárias
> - Um `SSLContext` por empresa, em cache, recriado na troca do certificado
> - Numeração com trava no banco por (empresa, modelo, série); número nunca reaproveitado; buracos viram inutilização
> - **Timeout nunca reenvia com número novo**: consulta pela chave; rejeição 204 (duplicidade) recupera o protocolo
> - Estados: `RASCUNHO → VALIDADA → ASSINADA → ENVIADA → AUTORIZADA | REJEITADA | DENEGADA → CANCELADA`
> - Todo XML enviado e recebido é guardado (auditoria)
> - Certificados criptografados em repouso (envelope encryption); senha nunca em log nem como argumento

### Regras de homologação

> [!note]
> - `tpAmb=2`
> - Na NF-e, nome do destinatário: `NF-E EMITIDA EM AMBIENTE DE HOMOLOGACAO - SEM VALOR FISCAL`
> - CNPJ do emitente igual ao do certificado
> - Inscrição estadual ativa no RS

### Web services da Sefaz RS (versão 4.00)

| Serviço | Homologação (NF-e) |
|---|---|
| Status | `https://nfe-homologacao.sefazrs.rs.gov.br/ws/NfeStatusServico/NfeStatusServico4.asmx` |
| Autorização | `https://nfe-homologacao.sefazrs.rs.gov.br/ws/NfeAutorizacao/NFeAutorizacao4.asmx` |
| Ret. autorização | `https://nfe-homologacao.sefazrs.rs.gov.br/ws/NfeRetAutorizacao/NFeRetAutorizacao4.asmx` |
| Consulta protocolo | `https://nfe-homologacao.sefazrs.rs.gov.br/ws/NfeConsulta/NfeConsulta4.asmx` |
| Inutilização | `https://nfe-homologacao.sefazrs.rs.gov.br/ws/nfeinutilizacao/nfeinutilizacao4.asmx` |
| Eventos | `https://nfe-homologacao.sefazrs.rs.gov.br/ws/recepcaoevento/recepcaoevento4.asmx` |

Produção: mesmo caminho em `nfe.sefazrs.rs.gov.br`. NFC-e: `nfce-homologacao.sefazrs.rs.gov.br` / `nfce.sefazrs.rs.gov.br`.
Lista completa em `dfe-core/src/main/resources/sefaz/webservices.properties`.
Ainda não cadastrados: Ambiente Nacional (`NFeDistribuicaoDFe`, eventos do destinatário), que entra na fase 8,
e SVC-AN (contingência do RS), que entra na fase 7.

---

## Como rodar (Windows / PowerShell)

> [!example] Atualizar e compilar
> A pasta `$HOME\Desktop\sistema_nfe` é um clone do repositório, na branch `main`.
> Em outra máquina, na primeira vez: `git clone https://github.com/Matheus2703/sistema_nfe.git`.
> ```powershell
> cd $HOME\Desktop\sistema_nfe
> git pull
> .\mvnw.cmd -q package -DskipTests
> ```

> [!example] Gerar a truststore ICP-Brasil (uma vez)
> Baixar o `ACcompactado.zip` no site do ITI ("Certificados das ACs da ICP-Brasil – arquivo único compactado").
> Ele pode ficar na pasta do projeto (está no `.gitignore`).
> ```powershell
> java -jar dfe-cli\target\dfe-cli.jar truststore --zip ACcompactado.zip
> ```

> [!example] Consultar o status da Sefaz RS
> ```powershell
> java -jar dfe-cli\target\dfe-cli.jar status --pfx "C:\caminho\certificado.pfx"
> ```
> Opções: `--modelo nfce`, `--ambiente producao`, `--tls 1.2|1.3|auto`, `--verbose`, `--truststore arquivo.p12`.
> A senha é pedida no terminal ou lida da variável `NFE_PFX_SENHA`. Para gravá-la no PowerShell use aspas
> simples (`setx NFE_PFX_SENHA 'senha'`): com aspas duplas, um `$` na senha é trocado. No `cmd`, não use aspas
> simples (elas são gravadas junto).
> O comando imprime a "Cadeia enviada": o último certificado deve ter sido emitido por uma raiz ICP-Brasil.

> [!example] Ver o handshake TLS (se vier HTTP 403)
> ```powershell
> java "-Djavax.net.debug=ssl:handshake" -jar dfe-cli\target\dfe-cli.jar status --pfx "C:\caminho\certificado.pfx"
> ```
> Procurar `Produced client Certificate handshake message`. `"Certificates": <empty list>` quer dizer que nenhum certificado foi enviado.

> [!example] Emitir a nota de teste (homologação)
> Copiar `docs\nota-teste.exemplo.properties` para `nota-teste.properties` (fica fora do git) e preencher
> com os dados reais da empresa (razão social, IE ativa no RS, endereço). O CNPJ vem do certificado.
> ```powershell
> java -jar dfe-cli\target\dfe-cli.jar emitir --pfx "C:\caminho\certificado.pfx" --nota nota-teste.properties --numero 1
> ```
> Saídas (códigos de retorno): 0 autorizada, 3 não autorizada (rejeitada, lote recusado, denegada ou não
> recebida), 4 pendente. Os XML ficam em `notas\`. Se a nota for rejeitada, corrigir o arquivo e emitir de
> novo com o mesmo número. Se ficar pendente ou sem resposta:
> ```powershell
> java -jar dfe-cli\target\dfe-cli.jar consultar --pfx "C:\caminho\certificado.pfx" --xml notas\<chave>-nfe.xml
> java -jar dfe-cli\target\dfe-cli.jar emitir --pfx "C:\caminho\certificado.pfx" --xml notas\<chave>-nfe.xml
> ```
> O segundo só quando a consulta disser que a Sefaz não conhece a nota (217).

> [!example] Carta de correção, cancelamento e inutilização (homologação)
> ```powershell
> java -jar dfe-cli\target\dfe-cli.jar cce --pfx "C:\caminho\certificado.pfx" --xml notas\<chave>-procNFe.xml --correcao "texto da correção"
> java -jar dfe-cli\target\dfe-cli.jar cancelar --pfx "C:\caminho\certificado.pfx" --xml notas\<chave>-procNFe.xml --justificativa "motivo do cancelamento"
> java -jar dfe-cli\target\dfe-cli.jar inutilizar --pfx "C:\caminho\certificado.pfx" --serie 1 --inicio 2 --fim 2 --justificativa "motivo da inutilização"
> ```
> Cada CC-e substitui a anterior: repita nela todas as correções já feitas. O cancelamento só vale até 24 horas
> depois da autorização. Os eventos são gravados em `notas\<chave>-evento-<tipo>-<seq>.xml` antes do envio e
> `notas\<chave>-procEvento-<tipo>-<seq>.xml` depois. Se ficar pendente ou sem resposta, reenviar o mesmo
> evento (ou só descobrir o resultado): `evento --xml notas\<chave>-evento-<tipo>-<seq>.xml`. Para a
> inutilização, basta repetir o mesmo comando.

> [!example] DANFE e e-mail
> ```powershell
> java -jar dfe-cli\target\dfe-cli.jar danfe --xml notas\<chave>-procNFe.xml
> java -jar dfe-cli\target\dfe-cli.jar email --xml notas\<chave>-procNFe.xml --para cliente@exemplo.com
> ```
> O `danfe` grava `notas\<chave>-danfe.pdf` (ou `--pdf <arquivo>`). O `email` usa as variáveis `NFE_SMTP_HOST`,
> `NFE_SMTP_PORTA` (587), `NFE_SMTP_USUARIO`, `NFE_SMTP_SENHA`, `NFE_SMTP_REMETENTE` e `NFE_SMTP_SEGURANCA`
> (`starttls`, `ssl` ou `nenhuma`). No Gmail, use uma "senha de app", não a senha da conta.

> [!example] Aplicação web (desenvolvimento)
> Precisa do Docker Desktop aberto (banco local e testes de integração).
> ```powershell
> docker compose up -d
> # chave mestra do cofre: gerar UMA vez e guardar fora do banco (perdê-la = reenviar os certificados)
> $b = New-Object byte[] 32; [Security.Cryptography.RandomNumberGenerator]::Create().GetBytes($b)
> setx NFE_CHAVE_MESTRA ([Convert]::ToBase64String($b))
> setx NFE_ADMIN_SENHA "uma-senha-forte"   # só na primeira subida; depois pode apagar
> # abrir um terminal novo (para o setx valer) e:
> java -jar app\target\sistema-nfe.jar --spring.profiles.active=dev
> ```
> Abrir http://localhost:8080 e entrar com `admin` e a senha acima. A truststore `icpbrasil.p12` da pasta atual
> é usada para falar com a Sefaz (ou `NFE_TRUSTSTORE`).

> [!example] Rodar os testes
> ```powershell
> .\mvnw.cmd verify
> ```
> Se o IDE (extensão Java da Red Hat) estiver aberto com o projeto, ele compila na mesma pasta `target\` e
> pode quebrar o build do Maven no meio ("Unresolved compilation problems" ou classes sumindo). Feche o
> IDE ou rode "Java: Clean Java Language Server Workspace" depois de mudar o `pom.xml`.

---

## Riscos

| Risco | Mitigação |
|---|---|
| Assinatura rejeitada (canonicalização ou namespace) | Resolver na fase 1 com testes de XML de referência |
| Mudança de Nota Técnica (reforma IBS/CBS) | Classes geradas dos XSD; acompanhar Portal Nacional e Portal DF-e SVRS |
| Regra fiscal errada | Contador valida os casos da fase 5 antes da produção |
| Vazamento de certificado | Cofre criptografado, senha separada, logs sem segredos, `.pfx` no `.gitignore` |
| Duplicidade ou buraco na numeração | Trava no banco, consulta por chave, inutilização |
| Certificado vencido | Aviso no CLI; na fase 7, alerta 30 dias antes |
| Sefaz mudar a lista de ACs aceitas ou a versão do TLS | Certificado sempre enviado; `--tls` configurável; diagnóstico com `javax.net.debug` |
| Validação de assinatura SHA-1 bloqueada no JDK 17+ | Desligar o modo seguro só ao validar XML da NF-e (fases 1 e 8) |

---

## Decisões tomadas

| Decisão | Escolha | Motivo |
|---|---|---|
| Linguagem | Java 21 | Domínio do time; XMLDSig, PKCS12 e TLS nativos no JDK ([ADR-001](ADR-001-linguagem-e-arquitetura.md)) |
| Biblioteca fiscal | Nenhuma ("do zero") | Controle total; custo: acompanhar MOC e NTs |
| Ordem | NF-e primeiro, NFC-e na fase 6 | Reduz o risco inicial |
| Tela | Thymeleaf + HTMX | Simples para um dev; sem SPA |
| Regime | Simples Nacional | Todos os emitentes iniciais |
| Build | Maven + Maven Wrapper | Não exige Maven instalado |
| TLS | 1.2 fixo (configurável) | A Sefaz RS não aceita TLS 1.3 (conferido em 27/11/2026) |
| Certificado do cliente | Gerente de chaves próprio, sempre envia | O padrão do Java não envia o certificado se a cadeia não chega a uma AC anunciada pela Sefaz |
| Aplicação web | Spring Boot 4.2 + Thymeleaf + htmx 2 + PostgreSQL + Flyway | O BOM do Boot passa a fixar as versões comuns de todos os módulos; htmx 2 em vez do 4 (mudanças incompatíveis no 4) |
| Certificados no banco | Envelope AES-256-GCM, chave mestra em variável de ambiente | Quem tem só o banco não abre os certificados; AAD com a empresa impede trocar certificado entre empresas |
| Schemas | PL_010h (espelho do sped-nfe) | Os usados no build são iguais aos pacotes oficiais PL_010h v1.03, PL_010d e PL_009p (conferido em 27/11/2026) |

## Em aberto

- [ ] Hospedagem: nuvem, VPS ou servidor próprio (o sistema roda em Docker em qualquer uma)
- [ ] Contador para validar o motor fiscal e o DANFE
- [x] Conferir os schemas PL_010h com o pacote oficial do Portal Nacional da NF-e (27/11/2026): os 12 usados no build, mais os de consulta de protocolo e inutilização (31 no total), são iguais aos oficiais. Fontes: PL_010h v1.03 de 13/11/2026, PL_010d (CNPJ alfanumérico) e PL_009p (`enviNFe`, `consStatServ` e outros)
- [x] Conferir os schemas de eventos (fase 2) e de distribuição DF-e (fase 8) com os pacotes oficiais próprios (27/11/2026): cancelamento, CC-e, inutilização, evento genérico e manifestação do destinatário estão iguais ou equivalentes aos oficiais. Dois estavam desatualizados e foram trocados pelos oficiais: `tiposDistDFe_v1.01` (Distribuição de DF-e v1.04, com CNPJ e chave alfanuméricos) e `e211110_v1.00` (eventos da NT 2025.002 v1.40)
- [x] Pull request da `fase-0-fundacao` para `main` ([PR #1](https://github.com/Matheus2703/sistema_nfe/pull/1), mergeado em 27/11/2026)
- [ ] Escolher a cópia principal do plano: esta nota do Obsidian ou `docs/PLANO.md` (hoje são iguais e precisam ser atualizadas juntas)

---

## Referências

- [Portal Nacional da NF-e](https://www.nfe.fazenda.gov.br/portal/principal.aspx): MOC, Notas Técnicas, schemas, web services
- [Portal DF-e SVRS](https://dfe-portal.svrs.rs.gov.br/)
- [Repositório ITI (cadeia ICP-Brasil)](https://www.gov.br/iti/pt-br/assuntos/repositorio)
- [Repositório do projeto](https://github.com/Matheus2703/sistema_nfe)
- NT 2026.007: NF-e sem IE para contribuinte exclusivo de IBS/CBS (autorização só pela SVRS)
