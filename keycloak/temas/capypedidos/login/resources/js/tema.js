// Claro u oscuro, igual que la tienda web. La tienda guarda la elección en una cookie de localhost,
// que también llega a esta página (:8180): las cookies no distinguen puertos.
(function () {
  var tema = document.cookie.match(/(?:^|; )capypedidos-tema=(claro|oscuro)/);
  if (tema) {
    document.documentElement.style.colorScheme = tema[1] === 'oscuro' ? 'dark' : 'light';
  }
})();
