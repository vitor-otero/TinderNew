# Sparkaboo

App de encontros gratuito para Android e iOS, com backend próprio. Tudo em Kotlin Multiplatform:
as telas e a lógica do app são as mesmas nos dois sistemas, e as regras de validação são compartilhadas com o servidor.

O nome interno do código continua `pertinho`. Veja "Trocar o nome" mais abaixo.

| Pasta | O que é |
| --- | --- |
| `core` | Modelos e regras usados pelo app e pelo backend |
| `shared` | O app: telas (Compose Multiplatform), estado e comunicação com o servidor |
| `androidApp` | Entrada do Android |
| `iosApp` | Projeto Xcode |
| `server` | Backend em Ktor com Postgres |

O Docker também roda o coturn, que retransmite áudio e vídeo das chamadas.

## O que já faz

- Conta com e-mail e senha, só para maiores de 18 anos; sair e apagar a conta
- Perfil com até 6 fotos, bio, cidade, interesses e preferências de idade, gênero e distância
- Descobrir pessoas arrastando os cartões: curtir, passar, desfazer e trocar de foto
- Busca por nome, cidade, bio ou interesse, com filtros
- Ver quem curtiu você, sem pagar
- Match e chat em tempo real
- Chamadas de voz e de vídeo entre quem deu match
- "O que eu busco" (namoro, algo casual, amizade) no perfil e como filtro
- Português, inglês e espanhol: segue o celular e dá para trocar no perfil
- Desfazer match, bloquear e denunciar

## Rodar o backend

Precisa só do Docker.

```sh
cp .env.example .env
docker compose up --build -d
curl http://localhost:8080/health   # responde "ok"
```

Com `SEED_DEMO=true` no `.env`, o servidor cria 10 perfis fictícios, e alguns deles já curtem quem se cadastra.
Os dados ficam em volumes do Docker. `docker compose down` mantém tudo; `docker compose down -v` apaga.

Se você já tinha um `.env` de uma versão anterior, acrescente a linha `TURN_SECRET=` com um valor seu.

## Rodar no Android

Abra a pasta no Android Studio e rode `androidApp` em um emulador com Android 9 ou mais novo.
Pela linha de comando: `./gradlew :androidApp:installDebug`.

O emulador já encontra o backend no seu computador. Em um celular físico, na mesma rede Wi-Fi, informe o IP do computador:

```sh
./gradlew :androidApp:installDebug -Ppertinho.serverUrl=http://192.168.0.10:8080
```

## Rodar no iOS

Precisa de um Mac com Xcode 16 ou mais novo e JDK 17 ou mais novo. Abra `iosApp/iosApp.xcodeproj` e rode em um simulador.
Para um iPhone físico, preencha `TEAM_ID` e troque `localhost` pelo IP do Mac em `iosApp/Configuration/Config.xcconfig`.

Na primeira vez, o Xcode baixa a biblioteca do WebRTC sozinho. O simulador não tem câmera; teste vídeo em um iPhone.

## Chamadas

A chamada toca quando a outra pessoa está com o app aberto. Toda chamada passa pelo coturn (porta 3478, UDP e TCP),
então funciona em qualquer rede e ninguém descobre o endereço IP do outro. O conteúdo vai criptografado de ponta a ponta.
Libere essa porta no firewall do servidor. Se o backend estiver atrás de um proxy ou CDN, preencha `TURN_HOST` com o
endereço público da máquina que roda o coturn. O vídeo consome a banda do servidor: conte com até 5 Mbps por chamada.

## Idiomas

Os textos ficam em `shared/src/commonMain/kotlin/app/pertinho/app/Strings.kt`. O projeto não compila se faltar uma tradução.
O servidor devolve códigos de erro, e o app escolhe o texto.

## Trocar o nome

- Telas: `APP_NAME` em `Strings.kt`
- Android: `android:label` em `androidApp/src/main/AndroidManifest.xml`
- iOS: `INFOPLIST_KEY_CFBundleDisplayName` em `iosApp/iosApp.xcodeproj/project.pbxproj`

O identificador nas lojas é `app.pertinho` (`applicationId` no Android e `BUNDLE_ID` no iOS).
Ele não pode mais mudar depois da primeira publicação, então decida antes.

## Testes

Os testes do backend usam um Postgres de verdade e **apagam o banco indicado**, então rode um só para eles:

```sh
docker run -d --rm --name pertinho-testes -e POSTGRES_PASSWORD=postgres -p 5433:5432 postgres:17-alpine
./gradlew :core:jvmTest :server:test
```

Use `TEST_DB_URL` para apontar para outro endereço.

## Antes de publicar

- Coloque o backend atrás de HTTPS. A versão final do Android recusa HTTP.
  Atrás de um proxy, o limite de tentativas de login passa a contar todos como um só endereço;
  instale o plugin `XForwardedHeaders` do Ktor para ele enxergar o IP de cada pessoa.
- Troque a senha do banco e o `TURN_SECRET`, e use `SEED_DEMO=false`.
- As denúncias ficam na tabela `reports`. As lojas exigem que alguém as analise, e ainda não há um painel para isso.
- Não há confirmação de e-mail, recuperação de senha nem notificações push.
  Sem push, mensagens e chamadas só avisam com o app aberto.
- No Android, a chamada pode perder microfone e câmera se a pessoa sair do app; falta um serviço em primeiro plano.
- Escreva a política de privacidade e os termos de uso (LGPD).
- As conexões de chat ficam na memória, então rode uma única instância do servidor.
