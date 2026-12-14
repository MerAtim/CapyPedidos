// Claro u oscuro, igual que la tienda web. La tienda guarda la elección en una cookie de localhost,
// que también llega a esta página (:8180): las cookies no distinguen puertos. Sin cookie, se sigue
// al sistema operativo. La clase tema-oscuro sirve para lo que light-dark() no cubre, como los logos.
(function () {
  var elegido = document.cookie.match(/(?:^|; )capypedidos-tema=(claro|oscuro)/);
  var sistema = window.matchMedia('(prefers-color-scheme: dark)');
  var raiz = document.documentElement;

  function aplicar() {
    var oscuro = elegido ? elegido[1] === 'oscuro' : sistema.matches;
    raiz.style.colorScheme = oscuro ? 'dark' : 'light';
    raiz.classList.toggle('tema-oscuro', oscuro);
  }

  aplicar();
  sistema.addEventListener('change', aplicar);
})();
