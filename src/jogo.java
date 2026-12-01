import java.awt.*;
import java.awt.event.*;
import java.io.File;
import java.net.URL;
import java.util.*;
import javax.imageio.ImageIO;
import javax.sound.sampled.*;
import javax.swing.*;

/**
 * Batalha Naval.
 * O tabuleiro usa linhas e colunas convencionais (horizontal x vertical).
 * Cada parte da embarcação é carregada de um arquivo PNG independente.
 */
public class jogo extends JFrame {
    private JComboBox<String> nivelCombo;
    private JLabel tirosLabel, statusLabel;
    private Tabuleiro tabuleiroVisual;

    private int tamanho, tirosRestantes, tirosUsados, partesRestantes;
    private int[][] tabuleiro;
    private boolean[][] tentativas;
    private boolean jogoAtivo;
    private int[][] indiceParte;
    private boolean[][] navioVertical;

    private final String[] nomes = {"", "Submarino", "Destroier", "Cruzador",
            "Encouraçado", "Porta-aviões"};
    private final int[] comprimentos = {0, 1, 2, 3, 4, 5};

    // imagens de água e sprites individuais de cada segmento:
    // spritesNavios[tipo][0 = horizontal / 1 = vertical][número da parte]
    private final Image[][][] spritesNavios = new Image[6][2][5];
    private Image imagemAgua;
    private Image imagemSplash;

    private Clip somAgua, somAcerto, somVitoria, somDerrota, somMusica;
    private boolean musicaLigada = false;
    private JButton musicaBotao;

    public jogo() {
        super("Batalha Naval");
        carregarImagens();
        carregarSons();

        setDefaultCloseOperation(JFrame.EXIT_ON_CLOSE);
        setLayout(new BorderLayout(10, 10));
        getContentPane().setBackground(new Color(12, 39, 61));

        JLabel titulo = new JLabel("BATALHA NAVAL", SwingConstants.CENTER);
        titulo.setForeground(new Color(230, 244, 255));
        titulo.setFont(new Font("SansSerif", Font.BOLD, 25));
        titulo.setBorder(BorderFactory.createEmptyBorder(14, 8, 8, 8));
        add(titulo, BorderLayout.NORTH);

        JPanel centro = new JPanel(new BorderLayout(8, 8));
        centro.setOpaque(false);

        JPanel controles = new JPanel(new FlowLayout(FlowLayout.CENTER, 12, 8));
        controles.setOpaque(false);
        JLabel nivel = new JLabel("Nível:");
        nivel.setForeground(Color.WHITE);
        controles.add(nivel);

        nivelCombo = new JComboBox<>(new String[]{
            "Fácil - 6x6 (30 tiros)",
            "Médio - 7x7 (35 tiros)",
            "Difícil - 8x8 (40 tiros)"
        });
        controles.add(nivelCombo);

        JButton novo = new JButton("Novo Jogo");
        controles.add(novo);

        musicaBotao = new JButton("Música: Off");
        musicaBotao.addActionListener(e -> alternarMusica());
        controles.add(musicaBotao);
        centro.add(controles, BorderLayout.NORTH);

        tabuleiroVisual = new Tabuleiro();
        centro.add(tabuleiroVisual, BorderLayout.CENTER);
        add(centro, BorderLayout.CENTER);

        JPanel rodape = new JPanel(new GridLayout(2, 1, 4, 4));
        rodape.setOpaque(false);
        tirosLabel = new JLabel("", SwingConstants.CENTER);
        tirosLabel.setForeground(Color.WHITE);
        tirosLabel.setFont(new Font("SansSerif", Font.BOLD, 17));
        statusLabel = new JLabel("Encontre todas as embarcações!", SwingConstants.CENTER);
        statusLabel.setForeground(new Color(190, 220, 240));
        statusLabel.setFont(new Font("SansSerif", Font.PLAIN, 14));
        rodape.add(tirosLabel);
        rodape.add(statusLabel);
        rodape.setBorder(BorderFactory.createEmptyBorder(4, 10, 14, 10));
        add(rodape, BorderLayout.SOUTH);

        novo.addActionListener(e -> iniciarJogo());
        nivelCombo.addActionListener(e -> statusLabel.setText(
                "Nível alterado. Clique em Novo jogo para iniciar."));

        setMinimumSize(new Dimension(720, 650));
        setSize(1100, 850);
        setLocationRelativeTo(null);
        iniciarJogo();
    }

    private void carregarImagens() {
        imagemAgua = carregarImagem("assets/imagens/agua.png");
        imagemSplash = carregarImagem("assets/imagens/splash.png");

        String[] arquivos = {"", "submarino", "destroier", "cruzador",
                "encouracado", "porta_avioes"};

        for (int tipo = 1; tipo <= 5; tipo++) {
            for (int orientacao = 0; orientacao <= 1; orientacao++) {
                String pasta = orientacao == 0 ? "horizontal" : "vertical";
                for (int parte = 1; parte <= comprimentos[tipo]; parte++) {
                    String caminho = "assets/imagens/embarcacoes/" + pasta + "/"
                            + arquivos[tipo] + "_parte_"
                            + String.format("%02d", parte) + ".png";
                    spritesNavios[tipo][orientacao][parte - 1] =
                            carregarImagem(caminho);
                }
            }
        }
    }

    /*
     * Procura primeiro em src/assets (execução comum pelo VS Code),
     * depois em assets (execução a partir de outra pasta) e por fim no classpath.
     */
    private Image carregarImagem(String caminho) {
        try {
            File arquivo = localizarArquivo(caminho);
            if (arquivo != null) return ImageIO.read(arquivo);
            URL recurso = getClass().getResource("/" + caminho);
            if (recurso != null) return ImageIO.read(recurso);
            System.out.println("Imagem não encontrada: " + caminho);
        } catch (Exception e) {
            System.out.println("Erro ao carregar imagem: " + caminho);
            e.printStackTrace();
        }
        return null;
    }

    private File localizarArquivo(String caminho) {
        File[] opcoes = {
            new File("src/" + caminho),
            new File(caminho),
            new File("../src/" + caminho)
        };
        for (File f : opcoes) if (f.isFile()) return f;
        return null;
    }

    private void carregarSons() {
        somAgua = carregarSom("assets/sons/SplashErrou.wav");
        somAcerto = carregarSom("assets/sons/ExplosaoAcertou.wav");
        somVitoria = carregarSom("assets/sons/Vitoria.wav");
        somDerrota = carregarSom("assets/sons/GameOver.wav");
        somMusica = carregarSom("assets/sons/musica_fundo.wav");
    }

    private Clip carregarSom(String caminho) {
        try {
            File arquivo = localizarArquivo(caminho);
            AudioInputStream audio;
            if (arquivo != null) {
                audio = AudioSystem.getAudioInputStream(arquivo);
            } else {
                URL recurso = getClass().getResource("/" + caminho);
                if (recurso == null) {
                    System.out.println("Som não encontrado: " + caminho);
                    return null;
                }
                audio = AudioSystem.getAudioInputStream(recurso);
            }
            Clip clip = AudioSystem.getClip();
            clip.open(audio);
            audio.close();
            return clip;
        } catch (Exception e) {
            System.out.println("Erro ao carregar som: " + caminho);
            e.printStackTrace();
            return null;
        }
    }

    private void tocarSom(Clip som) {
        if (som != null) {
            if (som.isRunning()) som.stop();
            som.setFramePosition(0);
            som.start();
        }
    }

    private void alternarMusica() {
        if (somMusica == null) {
            statusLabel.setText("Não foi possível carregar a música.");
            return;
        }
        musicaLigada = !musicaLigada;
        if (musicaLigada) {
            somMusica.setFramePosition(0);
            somMusica.loop(Clip.LOOP_CONTINUOUSLY);
            musicaBotao.setText("Música: On");
        } else {
            somMusica.stop();
            musicaBotao.setText("Música: Off");
        }
    }

    private void iniciarJogo() {
        int nivel = nivelCombo.getSelectedIndex();
        tamanho = nivel == 0 ? 6 : nivel == 1 ? 7 : 8;
        tirosRestantes = nivel == 0 ? 30 : nivel == 1 ? 35 : 40;

        int[] frota = nivel == 0
                ? new int[]{0, 4, 2, 1, 1, 1}
                : nivel == 1
                    ? new int[]{0, 4, 3, 1, 1, 1}
                    : new int[]{0, 6, 2, 2, 2, 1};

        tabuleiro = new int[tamanho][tamanho];
        tentativas = new boolean[tamanho][tamanho];
        indiceParte = new int[tamanho][tamanho];
        navioVertical = new boolean[tamanho][tamanho];

        tirosUsados = 0;
        partesRestantes = 0;
        jogoAtivo = true;

        ArrayList<Integer> navios = new ArrayList<>();
        for (int tipo = 1; tipo <= 5; tipo++) {
            for (int i = 0; i < frota[tipo]; i++) {
                navios.add(tipo);
                partesRestantes += comprimentos[tipo];
            }
        }
        navios.sort((a, b) -> Integer.compare(comprimentos[b], comprimentos[a]));
        if (!distribuir(navios, 0)) {
            JOptionPane.showMessageDialog(this, "Não foi possível distribuir a frota.");
            return;
        }
        tabuleiroVisual.repaint();
        atualizarTiros();
        statusLabel.setText("Clique em uma casa do tabuleiro para disparar.");
    }

    // Distribuição aleatória: cada embarcação pode ficar na horizontal ou vertical.
    private boolean distribuir(java.util.List<Integer> frota, int indice) {
        if (indice == frota.size()) return true;

        int tipo = frota.get(indice);
        int comp = comprimentos[tipo];
        ArrayList<int[]> opcoes = new ArrayList<>();

        for (int l = 0; l < tamanho; l++) {
            for (int c = 0; c < tamanho; c++) {
                opcoes.add(new int[]{l, c, 0});
                opcoes.add(new int[]{l, c, 1});
            }
        }
        Collections.shuffle(opcoes);

        for (int[] op : opcoes) {
            int l = op[0], c = op[1];
            boolean vertical = op[2] == 1;
            if (!cabe(l, c, comp, vertical)) continue;

            for (int p = 0; p < comp; p++) {
                int linha = l + (vertical ? p : 0);
                int coluna = c + (vertical ? 0 : p);
                tabuleiro[linha][coluna] = tipo;
                indiceParte[linha][coluna] = p;
                navioVertical[linha][coluna] = vertical;
            }

            if (distribuir(frota, indice + 1)) return true;

            for (int p = 0; p < comp; p++) {
                int linha = l + (vertical ? p : 0);
                int coluna = c + (vertical ? 0 : p);
                tabuleiro[linha][coluna] = 0;
                indiceParte[linha][coluna] = 0;
                navioVertical[linha][coluna] = false;
            }
        }
        return false;
    }

    private boolean cabe(int l, int c, int comp, boolean vertical) {
        if (vertical && l + comp > tamanho) return false;
        if (!vertical && c + comp > tamanho) return false;
        for (int p = 0; p < comp; p++) {
            int linha = l + (vertical ? p : 0);
            int coluna = c + (vertical ? 0 : p);
            if (tabuleiro[linha][coluna] != 0) return false;
        }
        return true;
    }

    private void atirar(int l, int c) {
        if (!jogoAtivo || l < 0 || c < 0 || l >= tamanho || c >= tamanho
                || tentativas[l][c]) return;

        tentativas[l][c] = true;
        tirosRestantes--;
        tirosUsados++;

        if (tabuleiro[l][c] == 0) {
            tocarSom(somAgua);
            statusLabel.setText("Água! Você não atingiu nenhuma embarcação.");
        } else {
            int tipo = tabuleiro[l][c];
            partesRestantes--;
            tocarSom(somAcerto);
            statusLabel.setText("ACERTO! Você atingiu: " + nomes[tipo] + ".");
        }

        atualizarTiros();
        if (partesRestantes == 0) {
            jogoAtivo = false;
            tocarSom(somVitoria);
            statusLabel.setText("VITÓRIA! Frota encontrada em " + tirosUsados + " tiros.");
            revelar();
            JOptionPane.showMessageDialog(this,
                    "Parabéns! Você encontrou toda a frota em " + tirosUsados + " tiros!",
                    "Vitória", JOptionPane.INFORMATION_MESSAGE);
        } else if (tirosRestantes == 0) {
            jogoAtivo = false;
            tocarSom(somDerrota);
            statusLabel.setText("FIM DE JOGO! Faltaram " + partesRestantes + " partes.");
            revelar();
            JOptionPane.showMessageDialog(this,
                    "Seus tiros acabaram! Ainda faltavam " + partesRestantes + " partes.",
                    "Fim de jogo", JOptionPane.WARNING_MESSAGE);
        }
        tabuleiroVisual.repaint();
    }

    private void revelar() {
        for (int l = 0; l < tamanho; l++)
            for (int c = 0; c < tamanho; c++)
                if (tabuleiro[l][c] != 0) tentativas[l][c] = true;
        tabuleiroVisual.repaint();
    }

    private void atualizarTiros() {
        tirosLabel.setText("Tiros restantes: " + tirosRestantes
                + "     |     Tiros utilizados: " + tirosUsados);
    }

    /**
     * Tabuleiro retangular convencional: colunas na horizontal e linhas na vertical.
     * O clique é convertido diretamente em linha e coluna, sem cálculo isométrico.
     */
    private class Tabuleiro extends JPanel {
        private int tamanhoCasa;
        private int origemX, origemY;

        Tabuleiro() {
            setOpaque(false);
            addMouseListener(new MouseAdapter() {
                @Override public void mouseClicked(MouseEvent e) {
                    if (tamanhoCasa <= 0) return;
                    int coluna = (e.getX() - origemX) / tamanhoCasa;
                    int linha = (e.getY() - origemY) / tamanhoCasa;
                    if (linha >= 0 && coluna >= 0
                            && linha < tamanho && coluna < tamanho
                            && e.getX() < origemX + tamanho * tamanhoCasa
                            && e.getY() < origemY + tamanho * tamanhoCasa) {
                        atirar(linha, coluna);
                    }
                }
            });
        }

        @Override protected void paintComponent(Graphics g) {
            super.paintComponent(g);
            if (tabuleiro == null) return;

            Graphics2D g2 = (Graphics2D) g.create();
            g2.setRenderingHint(RenderingHints.KEY_ANTIALIASING,
                    RenderingHints.VALUE_ANTIALIAS_ON);
            g2.setRenderingHint(RenderingHints.KEY_INTERPOLATION,
                    RenderingHints.VALUE_INTERPOLATION_BILINEAR);

            int disponivel = Math.min(getWidth() - 50, getHeight() - 40);
            tamanhoCasa = Math.max(35, Math.min(105, disponivel / tamanho));
            int lado = tamanho * tamanhoCasa;
            origemX = (getWidth() - lado) / 2;
            origemY = (getHeight() - lado) / 2;

            // Sombra externa mantém a profundidade visual do tabuleiro original.
            g2.setColor(new Color(0, 0, 0, 75));
            g2.fillRoundRect(origemX + 7, origemY + 8, lado, lado, 12, 12);

            for (int l = 0; l < tamanho; l++) {
                for (int c = 0; c < tamanho; c++) {
                    int x = origemX + c * tamanhoCasa;
                    int y = origemY + l * tamanhoCasa;

                    Color agua = ((l + c) % 2 == 0)
                            ? new Color(42, 139, 190) : new Color(34, 119, 169);
                    g2.setColor(agua);
                    g2.fillRect(x, y, tamanhoCasa, tamanhoCasa);

                    if (imagemAgua != null) {
                        g2.drawImage(imagemAgua, x + 2, y + 2,
                                tamanhoCasa - 4, tamanhoCasa - 4, this);
                    }

                    if (tentativas[l][c]) {
                        if (tabuleiro[l][c] == 0) {
                            if (imagemSplash != null) {
                                g2.drawImage(imagemSplash, x + 2, y + 2,
                                        tamanhoCasa - 4, tamanhoCasa - 4, this);
                            } else {
                                desenharErro(g2, x, y);
                            }
                        } else {
                            desenharParteNavio(g2, x, y, l, c);
                        }
                    }

                    g2.setColor(new Color(135, 213, 235));
                    g2.setStroke(new BasicStroke(1.5f));
                    g2.drawRect(x, y, tamanhoCasa, tamanhoCasa);
                }
            }

            // Coordenadas das colunas e linhas.
            g2.setFont(new Font("SansSerif", Font.BOLD, Math.max(12, tamanhoCasa / 6)));
            g2.setColor(new Color(230, 244, 255));
            for (int c = 0; c < tamanho; c++) {
                String letra = String.valueOf((char) ('A' + c));
                int tx = origemX + c * tamanhoCasa + tamanhoCasa / 2
                        - g2.getFontMetrics().stringWidth(letra) / 2;
                g2.drawString(letra, tx, origemY - 9);
            }
            for (int l = 0; l < tamanho; l++) {
                String numero = String.valueOf(l + 1);
                int tx = origemX - 25;
                int ty = origemY + l * tamanhoCasa + tamanhoCasa / 2
                        + g2.getFontMetrics().getAscent() / 2 - 2;
                g2.drawString(numero, tx, ty);
            }

            g2.dispose();
        }

        private void desenharErro(Graphics2D g, int x, int y) {
            g.setColor(new Color(210, 245, 255, 210));
            g.setStroke(new BasicStroke(3f));
            int margem = tamanhoCasa / 3;
            g.drawLine(x + margem, y + margem, x + tamanhoCasa - margem,
                    y + tamanhoCasa - margem);
            g.drawLine(x + tamanhoCasa - margem, y + margem,
                    x + margem, y + tamanhoCasa - margem);
        }

        private void desenharParteNavio(Graphics2D g, int x, int y, int l, int c) {
            int tipo = tabuleiro[l][c];
            int parte = indiceParte[l][c];
            int orientacao = navioVertical[l][c] ? 1 : 0;
            Image segmento = spritesNavios[tipo][orientacao][parte];

            if (segmento != null) {
                int margem = Math.max(2, tamanhoCasa / 24);
                g.drawImage(segmento, x + margem, y + margem,
                        tamanhoCasa - margem * 2, tamanhoCasa - margem * 2, this);
            } else {
                // Fallback visual caso o arquivo PNG de um segmento seja removido.
                g.setColor(new Color(42, 54, 65));
                g.fillRoundRect(x + 5, y + 5, tamanhoCasa - 10,
                        tamanhoCasa - 10, 14, 14);
                g.setColor(new Color(255, 190, 90));
                g.setStroke(new BasicStroke(3f));
                g.drawLine(x + tamanhoCasa / 3, y + tamanhoCasa / 3,
                        x + tamanhoCasa * 2 / 3, y + tamanhoCasa * 2 / 3);
                g.drawLine(x + tamanhoCasa * 2 / 3, y + tamanhoCasa / 3,
                        x + tamanhoCasa / 3, y + tamanhoCasa * 2 / 3);
            }
        }
    }

    // Principal.java é o único ponto de entrada recomendado.
}
