// Carrito del pedido para llevar: botones − / + y resumen con el total.
// Es solo una ayuda visual: el servidor vuelve a calcular el total con los precios de la base de datos.
(function () {
    var items = document.querySelectorAll('.pz-pedido-item');
    var lineas = document.getElementById('resumenLineas');
    var vacio = document.getElementById('resumenVacio');
    var total = document.getElementById('resumenTotal');
    if (!items.length || !lineas) {
        return;
    }
    var formato = new Intl.NumberFormat('es-CR');

    function cantidadDe(input) {
        var n = parseInt(input.value, 10);
        var max = parseInt(input.max, 10) || 20;
        if (isNaN(n) || n < 0) {
            n = 0;
        }
        return Math.min(n, max);
    }

    function actualizar() {
        var suma = 0;
        lineas.textContent = '';
        items.forEach(function (item) {
            var input = item.querySelector('input[type=number]');
            var cantidad = cantidadDe(input);
            if (cantidad > 0) {
                var precio = parseInt(item.dataset.precio, 10);
                suma += precio * cantidad;
                var li = document.createElement('li');
                li.className = 'd-flex justify-content-between gap-2';
                var nombre = document.createElement('span');
                nombre.textContent = cantidad + ' × ' + item.dataset.nombre;
                var monto = document.createElement('span');
                monto.textContent = '₡' + formato.format(precio * cantidad);
                li.appendChild(nombre);
                li.appendChild(monto);
                lineas.appendChild(li);
            }
        });
        vacio.hidden = suma > 0;
        total.textContent = formato.format(suma);
    }

    items.forEach(function (item) {
        var input = item.querySelector('input[type=number]');
        item.querySelector('.pz-menos').addEventListener('click', function () {
            input.value = Math.max(0, cantidadDe(input) - 1);
            actualizar();
        });
        item.querySelector('.pz-mas').addEventListener('click', function () {
            input.value = Math.min(parseInt(input.max, 10) || 20, cantidadDe(input) + 1);
            actualizar();
        });
        input.addEventListener('input', actualizar);
    });
    actualizar();
})();
