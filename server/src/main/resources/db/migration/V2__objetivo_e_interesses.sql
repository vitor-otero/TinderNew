ALTER TABLE users ADD COLUMN goal text;

-- Os interesses sugeridos passam a ser gravados por chave, para valerem em qualquer idioma.
UPDATE users SET interests = ARRAY(
    SELECT coalesce(m.key, i.name)
    FROM unnest(interests) WITH ORDINALITY AS i (name, position)
    LEFT JOIN (VALUES
        ('Fotografia', 'photography'),
        ('Café', 'coffee'),
        ('Viagens', 'travel'),
        ('Trilhas', 'hiking'),
        ('Vinho', 'wine'),
        ('Cinema', 'cinema'),
        ('Praia', 'beach'),
        ('Dança', 'dance'),
        ('Música', 'music'),
        ('Culinária', 'cooking'),
        ('Livros', 'books'),
        ('Cachorros', 'dogs'),
        ('Games', 'games'),
        ('Surfe', 'surfing'),
        ('Churrasco', 'barbecue'),
        ('Gatos', 'cats'),
        ('Corrida', 'running'),
        ('Arte', 'art'),
        ('Plantas', 'plants'),
        ('Academia', 'gym'),
        ('Futebol', 'football')
    ) AS m (name, key) ON m.name = i.name
    ORDER BY i.position
);
