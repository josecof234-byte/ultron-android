# Ultron para Android

Prototipo gratuito y de código abierto de un asistente de voz para Android, inspirado en OpenJarvis. La primera versión incluye chat con proveedores compatibles con las API de Ollama y OpenAI, dictado de voz, respuestas habladas y un acceso rápido para crear un evento/recordatorio en la agenda del teléfono.

## Estado y límites de esta versión

- **Voz y “Ultron”:** el reconocimiento se inicia desde la app; al comienzo de la frase debe decirse “Ultron”. Android no permite que una app escuche continuamente en segundo plano sin un servicio visible, permiso de micrófono y consumo adicional de batería. El modo manos libres permanente no está implementado.
- **Modelos:** Ollama usa su API `/api/chat`; OpenAI usa `/v1/chat/completions`. Configure URL y modelo en la app. Para Ollama en un teléfono físico, use la IP de la computadora en la misma red y habilite el acceso de Ollama a la red local. En el emulador, `10.0.2.2` apunta al equipo anfitrión. Esta app no incluye un modelo para ejecutar en el teléfono: Ollama suele correr en otro equipo, así que el modo avión no funcionará salvo que configure un servicio local accesible sin red externa.
- **OpenAI:** la clave se introduce en la sesión y no se guarda en disco. No comparta claves con endpoints Ollama ni con servidores que no controle.
- **Agenda:** el botón de recordatorio abre el formulario de calendario de Android; el usuario confirma y guarda el evento.
- **Correo, análisis de pantalla y control del escritorio:** aún no implementados. El correo requiere una integración OAuth explícita; la captura de pantalla requiere el consentimiento de MediaProjection; abrir programas, crear proyectos y controlar volumen/archivos de una computadora requieren un agente complementario para escritorio. Estas capacidades no se simulan en el teléfono.
- **Clima:** aún no implementado; consultar un pronóstico actualizado requiere conexión a un proveedor meteorológico.

## Abrir y ejecutar

Abra este repositorio en Android Studio y sincronice Gradle 8.9 o superior. Se requiere Android SDK 35 y JDK 17. Instale la app en un dispositivo o emulador Android 8.0 o superior. Conceda permiso de micrófono cuando use el dictado. Las llamadas a modelos necesitan permiso de red.

Para usar Ollama en la misma red, configure como endpoint `http://<IP-de-tu-equipo>:11434/api/chat` y un nombre de modelo descargado, por ejemplo `llama3.2`. El acceso HTTP sin cifrar se habilita para permitir endpoints locales; use solo redes de confianza. Para OpenAI, use el endpoint seguro `https://api.openai.com/v1/chat/completions`, el modelo deseado y su clave.

## Tecnologías

Android nativo (Java y APIs del sistema), sin SDKs de terceros. El proyecto es una base inicial; las funciones restantes deben añadirse con permisos específicos, integraciones seguras y un agente de escritorio opcional.
