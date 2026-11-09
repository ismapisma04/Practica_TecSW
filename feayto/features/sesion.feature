# language: es

Característica: Protección de la zona privada y cierre de sesión
  Como responsable de la seguridad de la aplicación
  Quiero que /menu solo sea accesible con una sesión válida
  Para que nadie acceda a la gestión municipal sin autenticarse

  # authGuard: sin sesión validada por beusu, /menu redirige a /login
  Escenario: Acceso directo a /menu sin sesión
    Dado que el usuario no ha iniciado sesión
    Cuando navega directamente a "/menu"
    Entonces permanece en la página de inicio de sesión

  # Auto-login: tras recargar (F5) la sesión se valida contra beusu y se mantiene
  Escenario: La sesión se mantiene al recargar la página
    Dado que el usuario ha iniciado sesión correctamente
    Cuando navega directamente a "/menu"
    Entonces se muestra el menú principal

  # Logout seguro: beusu revoca el token y se borran las cookies
  Escenario: Cerrar sesión
    Dado que el usuario ha iniciado sesión correctamente
    Cuando pulsa el botón "Cerrar Sesión"
    Entonces permanece en la página de inicio de sesión
    Y no se crea un token de sesión
