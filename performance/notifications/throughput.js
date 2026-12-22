(async () => {
    if (location.hostname !== 'localhost' || location.port !== '8091') {
        throw new Error('Ambiente inválido.');
    }

    const mode = prompt('Experimento: ms1 ou ms2');

    if (!['ms1', 'ms2'].includes(mode)) {
        throw new Error('Modo inválido.');
    }

    const current = await fetch('/api/session/current', {
        credentials: 'same-origin',
        headers: {
            'X-Session-Context': 'restore'
        }
    });

    if (!current.ok) {
        throw new Error(`Sessão indisponível: ${current.status}`);
    }

    const profile = await current.json();

    if (!profile.contextId) {
        throw new Error('Contexto indisponível.');
    }

    const batch = Date.now();
    const total = 100;
    let accepted = 0;

    console.log({mode, batch, total});

    for (let i = 0; i < total; i++) {
        const response = await fetch('/api/invitations', {
            method: 'POST',
            credentials: 'same-origin',
            headers: {
                'Content-Type': 'application/json',
                'X-Session-Context': profile.contextId
            },
            body: JSON.stringify({
                email: `throughput-${mode}-${batch}-${i}@example.org`,
                role: 'TEACHER'
            })
        });

        if (response.status !== 204) {
            throw new Error(
                `Lote ${batch}, requisição ${i}, HTTP ${response.status}`
            );
        }

        accepted++;

        if (accepted % 10 === 0) {
            console.log(`${accepted}/${total}`);
        }

        await new Promise(resolve => setTimeout(resolve, 300));
    }

    const result = {
        mode,
        batch,
        total,
        accepted
    };

    console.table([result]);
    console.log(JSON.stringify(result));

    return result;
})();