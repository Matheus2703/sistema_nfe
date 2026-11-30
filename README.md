# sistema_nfe

Emissor próprio de **NF-e (55)** e **NFC-e (65)** para a **Sefaz RS**, multiempresa, em Java.
Começa em **homologação**. Nenhuma biblioteca fiscal pronta: o XML é gerado a partir dos
schemas oficiais, assinado e enviado direto aos web services da Sefaz.

- Plano completo e fases: [docs/PLANO.md](docs/PLANO.md)
- Decisão de linguagem e arquitetura: [docs/ADR-001-linguagem-e-arquitetura.md](docs/ADR-001-linguagem-e-arquitetura.md)

## Situação atual: fase 0 (fundação) concluída

| Item | Status |
|---|---|
| Projeto Maven multi-módulo (Java 21) | ✅ |
| Classes Java geradas dos XSD oficiais (pacote PL_010h, já com IBS/CBS) | ✅ |
| Leitura do certificado A1 (.pfx) com CNPJ, titular e validade | ✅ |
| TLS mútuo com certificado por empresa + truststore ICP-Brasil opcional | ✅ |
| Certificado da empresa sempre enviado no handshake (independe da lista de ACs anunciada pela Sefaz) | ✅ testado com Sefaz falsa que anuncia só a raiz |
| Envelope SOAP 1.2 e leitura do retorno / SOAP Fault | ✅ |
| Validação XSD antes de enviar | ✅ |
| Endereços dos web services do RS (NF-e e NFC-e, homologação e produção) | ✅ |
| Consulta de status do serviço (`NFeStatusServico4`) | ✅ testado com Sefaz falsa local |
| **Status 107 na homologação real da Sefaz RS** | ✅ recebido em 27/11/2026 |
| NF-e mínima (CSOSN 102), chave de acesso, assinatura XMLDSig e lote `enviNFe` | ✅ validados nos XSD oficiais |
| Autorização síncrona (`NFeAutorizacao4`), `nfeProc` e consulta protocolo (`NFeConsultaProtocolo4`) | ✅ testados com Sefaz falsa local (timeout, 103, 204) |
| Comandos `emitir` e `consultar` no `dfe-cli` (só homologação) | ✅ modelo da nota em `docs/nota-teste.exemplo.properties` |
| **Primeira NF-e autorizada (cStat 100) na homologação** | ✅ 30/11/2026, protocolo `143260001912014` |
| Cancelamento (110111), carta de correção (110110) e inutilização; comandos `cancelar`, `cce`, `evento` e `inutilizar` | ✅ testados com Sefaz falsa local (573, timeout, CC-e com sequência repetida) |
| **Cancelamento, CC-e e inutilização na homologação** | ✅ 30/11/2026: CC-e 135, cancelamento 135 (nota 101), inutilização 102 |
| DANFE A4 em PDF (módulo `dfe-danfe`) e envio por e-mail; comandos `danfe` e `email` | ✅ testados (código de barras lido por leitor real, SMTP falso local) |
| **DANFE aprovado pelo contador** | ⏳ aguardando |
| Aplicação web (módulo `app`): login, usuários, empresas isoladas, cofre de certificados cifrado, painel | ✅ base pronta (fase 4a); cadastros e emissão a seguir |

## Estrutura

```
sistema_nfe/
├── dfe-core/   Núcleo DF-e em Java puro (sem Spring): schemas, certificado, TLS, SOAP, serviços
│   └── src/main/resources/
│       ├── schemas/PL_010h/       XSD oficiais da NF-e (Nota Técnica vigente)
│       └── sefaz/webservices.properties   endereços dos web services
├── dfe-danfe/  DANFE em PDF (PDFBox) e envio da nota por e-mail
├── dfe-cli/    Linha de comando para testar a comunicação com a Sefaz
└── app/        Aplicação web multiempresa (Spring Boot, Thymeleaf + htmx, PostgreSQL)
```

Pacotes do `dfe-core`:

| Pacote | Responsabilidade |
|---|---|
| `comum` | `Ambiente`, `UF`, `ModeloDocumento` |
| `certificado` | `CertificadoA1`: abre o .pfx, lê CNPJ (OID ICP-Brasil 2.16.76.1.3.3), validade |
| `xml` | `Xml` (JAXB ⇄ DOM ⇄ texto sem prefixos, leitura segura contra XXE), `ValidadorXsd` |
| `ws` | `CatalogoWebServices`, `ContextoTls`, `EnvelopeSoap`, `ClienteSefaz` |
| `servico` | `ConsultaStatusServico` (os próximos serviços entram aqui) |
| `br.inf.portalfiscal.nfe` | classes geradas automaticamente dos XSD (em `target/`, não editar) |

## Pré-requisitos

- Java 21 ou superior (JDK, ex.: Temurin 21)
- Não precisa instalar o Maven: o projeto traz o Maven Wrapper (`mvnw` / `mvnw.cmd`), que baixa a versão certa sozinho
- Certificado A1 (e-CNPJ, .pfx) de uma empresa com inscrição estadual ativa no RS

## Compilar e testar

Linux/macOS:

```bash
./mvnw verify
```

Windows (PowerShell, na pasta do projeto):

```powershell
.\mvnw.cmd verify
```

Os testes não precisam de certificado nem de internet: geram certificados de teste e
sobem uma "Sefaz falsa" local que exige certificado do cliente, como a real.

## Primeiro marco: status 107 na homologação da Sefaz RS

0. Baixe o projeto com o Git (na primeira vez) e atualize com `git pull` depois:

   ```bash
   git clone https://github.com/Matheus2703/sistema_nfe.git
   cd sistema_nfe
   git pull
   ```

1. Na pasta principal do projeto (onde está o `pom.xml`), gere o jar:

   Linux/macOS:

   ```bash
   ./mvnw -q package -DskipTests
   ```

   Windows (PowerShell):

   ```powershell
   .\mvnw.cmd -q package -DskipTests
   ```

   O arquivo gerado fica em `dfe-cli/target/dfe-cli.jar`.

2. Rode, com a senha numa variável de ambiente (nunca como argumento):

   Linux/macOS:

   ```bash
   export NFE_PFX_SENHA='sua-senha'
   java -jar dfe-cli/target/dfe-cli.jar status --pfx /caminho/certificado.pfx
   ```

   Windows (PowerShell):

   ```powershell
   $env:NFE_PFX_SENHA = 'sua-senha'
   java -jar dfe-cli\target\dfe-cli.jar status --pfx C:\caminho\certificado.pfx
   ```

   Se não definir `NFE_PFX_SENHA`, a senha é pedida no terminal.

3. Resultado esperado:

   ```
   cStat    : 107
   xMotivo  : Servico em Operacao
   OK: serviço em operação.
   ```

Outras opções: `--modelo nfce`, `--ambiente producao`, `--verbose` (mostra o XML enviado
e recebido) e `--truststore`. Para só conferir o certificado:
`java -jar dfe-cli/target/dfe-cli.jar certificado --pfx certificado.pfx`.

Também dá para rodar o teste automatizado contra a Sefaz real:

```bash
NFE_PFX=/caminho/certificado.pfx NFE_PFX_SENHA='sua-senha' ./mvnw -pl dfe-core test -Dtest=SefazHomologacaoRealTest
```

### Se der erro "O Java não confia no certificado do servidor da Sefaz"

O Java não traz a cadeia de certificados da ICP-Brasil. O próprio programa monta a truststore:

1. Baixe no site do ITI (gov.br/iti → Repositório → "Certificados das ACs da ICP-Brasil –
   arquivo único compactado") o arquivo `ACcompactado.zip`. Não precisa descompactar.
2. Na pasta de onde você roda o programa, gere a truststore:

   ```bash
   java -jar dfe-cli/target/dfe-cli.jar truststore --zip /caminho/ACcompactado.zip
   ```

   Isso cria o `icpbrasil.p12` (senha `changeit`) na pasta atual.
3. Rode o `status` de novo a partir da mesma pasta: o `icpbrasil.p12` é usado automaticamente.
   Para usar outro arquivo, passe `--truststore caminho.p12`.

### Se a Sefaz responder HTTP 403

A Sefaz RS só aceita TLS 1.2 e pede o certificado do cliente no handshake, anunciando como
aceitas apenas as raízes (da ICP-Brasil: v2, v5, v10 e v12, conferido em 27/11/2026). O
gerente de chaves padrão do Java deixaria de enviar um `.pfx` que traz só o certificado da
empresa; o `dfe-core` usa um gerente próprio que sempre envia o certificado.

Se ainda vier 403:

1. Confira a "Cadeia enviada" que o comando `status` imprime: o último certificado deve ter sido
   emitido por uma raiz ICP-Brasil.
2. Veja o handshake e procure `Produced client Certificate handshake message`. Se logo abaixo
   aparecer `"Certificates": <empty list>`, nenhum certificado foi enviado:

   ```bash
   java -Djavax.net.debug=ssl:handshake -jar dfe-cli/target/dfe-cli.jar status --pfx certificado.pfx
   ```

3. Se o certificado foi enviado, o motivo é outro: certificado revogado, ou empresa sem acesso
   ao ambiente de homologação.

### Certificado vencido

A Sefaz recusa certificado vencido. O programa avisa quando o certificado está fora da
validade; nesse caso, use um A1 válido de uma empresa com inscrição estadual ativa no RS.

## Segurança

- Arquivos `.pfx`, `.p12`, `.jks`, `.pem`, `.key` e `.env` estão no `.gitignore`. **Nunca** faça commit de certificado ou senha.
- A senha do certificado não é aceita como argumento de linha de comando.
- XML recebido é lido com DOCTYPE proibido (proteção contra XXE).

## Atualizar para uma nova Nota Técnica

1. Baixe o novo pacote de schemas no Portal Nacional da NF-e.
2. Coloque em `dfe-core/src/main/resources/schemas/<novo-pacote>/`.
3. Atualize `schemaDirectory` em `dfe-core/pom.xml` e `ValidadorXsd.PACOTE_PADRAO`.
4. Rode `./mvnw verify`: as classes são regeneradas e os testes mostram o que quebrou.

Os schemas atuais (PL_010h) vieram do espelho público mantido pelo projeto
nfephp-org/sped-nfe. Em 27/11/2026, os usados no build foram conferidos com os pacotes
oficiais do portal (PL_010h v1.03, PL_010d e PL_009p) e são iguais. Os de eventos e de
distribuição DF-e também foram conferidos com os pacotes próprios; os dois que estavam
desatualizados (`tiposDistDFe_v1.01` e `e211110_v1.00`) foram trocados pelos oficiais.
