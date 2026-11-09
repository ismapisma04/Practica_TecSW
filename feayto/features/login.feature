# language: es

Característica: Inicio de sesión
  Como empleado de ayuntamiento registrado
  Quiero iniciar sesión
  Para acceder a las funcionalidades de la aplicación

  # Caso de uso Login, escenario normal (RT-AUT-01)
  Escenario: Inicio de sesión correcto
    Dado que el usuario está en la página de inicio de sesión
    Cuando introduce credenciales válidas
    Y pulsa el botón de iniciar sesión
    Entonces se muestra el menú principal
    Y se ha creado un token de sesión

  # Caso de uso Login, escenario alternativo (401)
  Escenario: Inicio de sesión con credenciales incorrectas
    Dado que el usuario está en la página de inicio de sesión
    Cuando introduce credenciales incorrectas
    Y pulsa el botón de iniciar sesión
    Entonces permanece en la página de inicio de sesión
    Y se muestra un mensaje de error
    Y no se crea un token de sesión

  Esquema del escenario: Rechazo de credenciales no válidas
    Dado que el usuario está en la página de inicio de sesión
    Cuando introduce el email "<email>" y la contraseña "<pwd>"
    Y pulsa el botón de iniciar sesión
    Entonces permanece en la página de inicio de sesión
    Y se muestra un mensaje de error

    Ejemplos:
      | email                | pwd        |
      | inexistente@uclm.es  | Cualquiera1 |
      | noexiste@ejemplo.es  | Otra12345  |
