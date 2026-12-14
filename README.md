# Natsuki Chat (Android nativo · Kotlin + Jetpack Compose)

Chat e chamada de voz com a Natsuki. APK pronto: `dist/NatsukiChat.apk`.

- **Avatar animado**: piscar, boca a falar, 5 expressões (neutral, happy, angry, embarrassed, sad)
- **Chamada**: microfone → texto (SpeechRecognizer) → resposta → voz (TextToSpeech)
- **Histórico** guardado localmente; **modo demonstração** sem chave de IA
- **IA real**: Definições → chave da API Anthropic

Build: `ANDROID_HOME=/opt/android-sdk ./gradlew :app:assembleRelease`
