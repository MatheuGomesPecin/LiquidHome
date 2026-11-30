# Liquid Home — sua tela inicial para a TV Marson

Launcher para Android TV com o visual Liquid Glass. Quando estiver instalado e
definido como padrão, a TV liga direto nele.

**O que ele faz**
- Relógio grande com data e saudação, e o estado da internet (Wi-Fi ou cabo)
- **Meu PC** e **Console**: trocam a TV para a entrada HDMI certa com um clique
- Fileira com os seus apps. Você escolhe quais aparecem e em que ordem
- **Todos os apps**: lista tudo o que está instalado
- Animações suaves: o fundo muda de cor com o item em foco, os cartões crescem
  com efeito de mola, um brilho passa pelo vidro e os painéis deslizam

**Controles**
| Botão | Na fileira | Em um painel |
|---|---|---|
| ← → | anda entre os itens | — |
| ↑ ↓ | vai para o botão de configurações | anda entre as opções |
| OK | abre o app ou troca de entrada | escolhe a opção |
| Segurar OK (ou Menu) | abre o painel de opções | — |
| Voltar | — | fecha o painel |

Em **Todos os apps**, segure OK em um app para colocar ou tirar ele da tela inicial.

---

## Passo 1 — Instalar o Android Studio (no PC)

1. Baixe em **developer.android.com/studio** e instale com as opções padrão.
2. Abra uma vez e deixe ele baixar o "Android SDK". Pode demorar uns 10 minutos.

## Passo 2 — Gerar o APK

1. No Android Studio: **File › Open** e escolha a pasta **LiquidHome** (esta pasta).
2. Espere a barra de baixo terminar o "Gradle sync". Na primeira vez ele baixa
   uns arquivos, então precisa de internet. Se aparecer
   "Trust project?", clique em **Trust**.
3. Menu **Build › Build App Bundle(s) / APK(s) › Build APK(s)**.
4. Quando terminar, clique em **locate** no aviso. O arquivo é
   `app/build/outputs/apk/debug/app-debug.apk`.

> Se der erro no sync, copie a mensagem vermelha e me mande que eu corrijo.

## Passo 3 — Ligar a depuração na TV

1. Na TV: **Configurações › Preferências do dispositivo › Sobre**
   (em algumas Marson fica em **Configurações › Sistema › Sobre**).
2. Clique **7 vezes** em **Build** (ou "Versão"). Aparece "Você agora é um desenvolvedor".
3. Volte e entre em **Opções do desenvolvedor**. Ligue **Depuração USB** e,
   se existir, **Depuração por rede / ADB por Wi-Fi**.
4. Anote o IP da TV em **Configurações › Rede › (sua rede)**. Exemplo: `192.168.0.25`.

## Passo 4 — Instalar pelo PC (ADB)

O ADB já vem com o Android Studio. No Windows, ele fica em
`C:\Users\SEU_USUARIO\AppData\Local\Android\Sdk\platform-tools`.
Abra essa pasta, clique na barra de endereço, digite `cmd` e aperte Enter.

```
adb connect 192.168.0.25
adb install -r caminho\para\app-debug.apk
```

Na primeira conexão, a TV pergunta se você permite a depuração. Escolha **Sempre permitir** e **OK**.

> Sem PC por perto? Também dá para copiar o APK num pendrive e instalar com
> um gerenciador de arquivos na TV (por exemplo, o do F-Droid que você já tem).

## Passo 5 — Fazer a TV ligar direto nele

Aperte o botão **Home** do controle. Se a TV perguntar qual tela inicial usar,
escolha **Liquid Home** e **Sempre**.

Se ela não perguntar (é comum em TVs), desative a tela inicial da Marson pelo PC:

```
adb shell cmd package resolve-activity --brief -a android.intent.action.MAIN -c android.intent.category.HOME
```

A última linha mostra o pacote da tela inicial atual, no formato
`pacote/atividade`. Por exemplo: `com.cvte.tv.launcher/.MainActivity`.
Desative só a parte antes da `/`:

```
adb shell pm disable-user --user 0 com.cvte.tv.launcher
```

(Troque `com.cvte.tv.launcher` pelo nome que apareceu na sua TV.)

Se esse primeiro comando não funcionar na sua versão do Android, liste os
launchers instalados e procure o da Marson:

```
adb shell pm list packages | findstr /i "launcher home"
```

Reinicie a TV e ela vai ligar direto no Liquid Home.

### Para desfazer (voltar a tela da Marson)

```
adb shell pm enable com.cvte.tv.launcher
```

Nada é apagado. O sistema da Marson continua inteiro na TV, só fica desativado.

---

## Otimizar TV (tirar a tela da Marson e os anúncios)

Dentro do Liquid Home, aperte **↑** no controle até chegar em **Ajustes** (canto de
cima, à direita) e aperte OK. Lá fica a tela **Otimizar TV**:

- Ela encontra a tela inicial da Marson e os apps de anúncio e já deixa esses
  itens marcados. Os apps de fábrica aparecem desmarcados, e você escolhe se quer tirar.
- **Otimizar agora**: define o Liquid Home como tela inicial, desativa o que
  está marcado e libera a memória. É um botão só.
- **Restaurar tudo**: reativa tudo o que foi desativado.
- Partes essenciais do sistema (imagem, HDMI, Wi-Fi, controle, configurações)
  ficam protegidas e nem aparecem na lista.

### Por que precisa do Shizuku

O Android não deixa nenhum app desativar apps do sistema por conta própria.
O **Shizuku** é um app gratuito e conhecido que libera essa permissão para o
Liquid Home. Configure assim:

1. Baixe o APK do Shizuku em **github.com/RikkaApps/Shizuku/releases** e instale na TV.
2. Abra o Shizuku na TV e escolha **Iniciar conectando a um computador**. Toque
   em **Ver comando** e copie o comando que aparece.
3. No PC (com a TV conectada pelo ADB, como no Passo 4), rode o comando copiado.
   Ele começa com `adb shell`. Não precisa ter root.
4. Volte ao Liquid Home → **Ajustes** → **Permitir acesso** → confirme na TV.
5. Aperte **Otimizar agora**.

Se a sua TV tiver Android 11 ou mais novo, o Shizuku também pode ser iniciado
pela opção **Depuração por Wi-Fi**, direto na TV e sem PC.

Quando a TV reinicia, o Shizuku desliga, mas os apps continuam desativados.
Você só precisa iniciar o Shizuku de novo se quiser restaurar ou mudar a lista.

## PC e Console

Na primeira vez, o app liga **Meu PC** ao 1º HDMI e **Console** ao 2º, se a TV
informar as entradas. Para mudar: na fileira, segure OK em "Meu PC" e escolha
**Escolher entrada ou app**.

Se a TV não trocar de entrada (algumas placas usam um sistema próprio),
escolha no mesmo menu o app de **Fonte / TV / Entradas** da Marson. Assim o
atalho abre a tela de entradas da TV.

## Personalizar

- Cor de destaque: `Accent` em `app/src/main/java/br/liquid/home/ui/Glass.kt`
- Apps que aparecem sozinhos na primeira vez: `DEFAULT_FAVORITES` em `Repo.kt`
- Tamanhos e posições: `ui/Home.kt`. A tela é desenhada em 960 × 540 e se
  ajusta sozinha a HD, Full HD e 4K.
