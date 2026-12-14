# GSC: Gestor de Salas de Cómputo

Sistema de gestión, reserva y control de acceso en tiempo real para las salas de cómputo de la Facultad de Medicina de la Universidad Nacional de Colombia.

## Descripción

GSC optimiza el préstamo individual de computadores para estudiantes y la reserva de salas completas por parte de docentes y administrativos. Permite a los monitores gestionar el uso de los espacios, controlar el estado de los equipos en tiempo real y mantener un historial detallado de préstamos.

---

## Stack Tecnológico

* **Lenguaje:** Java 17 LTS
* **Framework Backend:** Spring Boot (Spring MVC, Tomcat embebido)
* **Frontend:** Thymeleaf + HTML5/CSS3
* **Base de Datos:** PostgreSQL
* **Contenerización:** Docker & Docker Compose
* **Gestor de Construcción:** Maven

---

## Guía de Instalación y Despliegue

### Requisitos Previos

* Docker y Docker Desktop
* Git
* JDK-17 (opcional para entorno de desarrollo)

Para el despliegue Docker automáticamente usa las imágenes de Temurin JDK-17 y JRE-17.

### Clonar el repositorio
En el servidor (o en el entorno de desarrollo) abrir una ventana de consola y ejecutar:
```console
git clone https://github.com/angelapuzzle/GSC
cd GSC
```

### Construir la imagen del servidor
En la ventana de consola ejecutar:
```console
docker compose build
```

### Ejecutar la imagen del servidor
En la ventana de consola ejecutar:
```docker compose up```

### Usar la aplicación
Para usar la aplicación se abre en los navegadores `http://[example.com]:8080/` y se inicia sesión ya sea con un usuario de administración o con un usuario de sala, el sistema automáticamente redirigirá a la página correcta en base al rol.

### Entorno de desarrollo
Para el entorno de desarrollo puede ser conveniente usar JDK-17 fuera de Docker, en especial para la ejecución de pruebas
En la ventana de consola ejecutar:
```console
docker compose up -d postgres
./mvnw {args}
```

### Pruebas en el entorno de desarrollo
Para ejecutar las pruebas unitarias se usa el perfil `test`
```console
docker compose up -d postgres
./mvnw test
```

Se puede revisar el coverage de código después de ejecutar las pruebas unitarias abriendo `target\site\jacoco\index.html` en el navegador.

### Credenciales preconfiguradas

| Rol | Username | Password | Nivel de Acceso |
| :--- | :--- | :--- | :--- |
| Admin | `admin` | `admin123` | Administración completa del sistema (`/sala/seleccionar`, `/sala/monitoreo`, `/sala/registro`, `/sala/reservas`) |
| Monitor | `monitor1` | `monitor1123` | Seleccion sala, monitoreo de equipos y gestión de reservas (`/sala/seleccionar`, `/sala/monitoreo`, `/sala/reservas`) |
| Monitor | `monitor2` | `monitor2123` | Seleccion sala, monitoreo de equipos y gestión de reservas (`/sala/seleccionar`, `/sala/monitoreo`, `/sala/reservas`) |
| Monitor | `monitor3` | `monitor3123` | Seleccion sala, monitoreo de equipos y gestión de reservas (`/sala/seleccionar`, `/sala/monitoreo`, `/sala/reservas`) |
| Monitor | `monitor4` | `monitor4123` | Seleccion sala, monitoreo de equipos y gestión de reservas (`/sala/seleccionar`, `/sala/monitoreo`, `/sala/reservas`) |
| Sala | `sala1` | `sala1123` | Registro de ingreso y salida en la Sala1 (`/sala/registro`) |
| Sala | `sala2` | `sala2123` | Registro de ingreso y salida en la Sala2 (`/sala/registro`) |
| Sala | `sala3` | `sala3123` | Registro de ingreso y salida en la Sala3 (`/sala/registro`) |
| Sala | `sala4` | `sala4123` | Registro de ingreso y salida en la Sala4 (`/sala/registro`) |

## Uso de IA

Durante el desarrollo del proyecto se usó inteligencia artificial generativa (gemini) como herramienta de apoyo. Se empleó para generar el esquema de archivos inicial del proyecto (incluyendo el pom.xml) y, posteriormente, para investigar a fondo cómo implementar cada sección en spring boot, sin embargo, la mayoría del código fue escrito manualmente utilizando la IA para revisar la correcta sintaxis e implementación. Además, se utilizó ChatGPT como apoyo para analizar y depurar el módulo de historial de salas, revisar cambios en RoomHistoryService, RoomHistoryController y RoomHistoryGUI.html, y diseñar o ajustar pruebas de RoomHistoryServiceTest y RoomHistoryControllerTest. Gemini se utilizó para RoomBookingGUI, para ajustar RoomBookingController y verificar lógica para la capa de servicios. Las sugerencias se contrastaron con el código y se validaron mediante pruebas automatizadas. Se hizo uso de Gemini para depurar,  optimizar y validar los cambios en los archivos HistoryViewerGUI e HistoryRegistry, además de crear las pruebas correspondientes para HistoryComputadorTest, UsuarioServiceTest, AppUserAuthServiceTest e HistoryRegistryServiceTest. Se utilizó Gemini como herramienta de apoyo para revisar la correcta sintaxis y para la revision y prevencion temprana de errores en los archivos de RoomStatusManager, RoomMonitoringGUI, UserRegistrationGUI y RoomStatusManagerTest, sin embargo cada sugerencia fue revisada y contrastada, con pruebas funcionales explorando los distintos escenarios antes de implementarla.

## Gatito Veterano de Guerra
Este es Walter, es un gatito que sobrevivió a todo el proceso de creación de este proyecto hasta el día de hoy.

🐈☕ <- Walter

Todos amamos a Walter.

Darwin se demoró tanto actualizando el README que Walter consiguió un amigo

🐈‍⬛❤️ <- Jesse

También amamos a Darwin.

## Equipo de Desarrollo

* **Laura María Gómez Cabra** — `lgomezcab@unal.edu.co`
* **Ángela Camila Siabato Londoño** — `jsiabatol@unal.edu.co`
* **Nicolás Gómez León** — `nigomezl@unal.edu.co`
* **Esteban Ruiz López** — `esruizl@unal.edu.co`
* **Darwin Josué Ojeda Torres** — `dojedat@unal.edu.co`

**Curso:** Ingeniería de Software 1  
**Profesora:** Magda Lucía Mejía Torres  
**Universidad Nacional de Colombia** — 2026
