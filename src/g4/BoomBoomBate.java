package g4;
import robocode.*;
import java.awt.Color;

import static robocode.util.Utils.normalRelativeAngleDegrees;

interface Estrategia {
    void executar(BoomBoomBate robo);
}

class Procurar implements Estrategia {
    @Override
    public void executar(BoomBoomBate robo) {
        robo.setTurnRadarRight(20);

        if (robo.naBorda()) {
            robo.irParaCentro();
        } else {
            robo.setAhead(0);
        }

        robo.execute();
    }
}

class Atacar implements Estrategia {
    ScannedRobotEvent e;

    public Atacar(ScannedRobotEvent evento) {
        e = evento;
    }

    @Override
    public void executar(BoomBoomBate robo) {
        if (robo.getRadarTurnRemaining() == 0) {
            robo.setTurnRadarRight(360);
        }

        if (robo.naBorda()) {
            robo.irParaCentro();
        }

        double abs = robo.getHeading() + e.getBearing();
        double giroCanhao = normalRelativeAngleDegrees(abs - robo.getGunHeading());
        double giroRadar = normalRelativeAngleDegrees(abs - robo.getRadarHeading());
        double dist = e.getDistance();
        double rad = Math.toRadians(abs);

        // canhão
        robo.setTurnGunRight(giroCanhao);

        // radar trava no alvo
        double extra = Math.min(45, Math.toDegrees(Math.atan(36.0 / Math.max(dist, 1))));
        robo.setTurnRadarRight(giroRadar + (giroRadar >= 0 ? extra : -extra));

        double ex = robo.getX() + dist * Math.sin(rad);
        double ey = robo.getY() + dist * Math.cos(rad);
        double perp = rad + Math.PI / 2;
        double desvio = 30 * robo.getDirecao();
        double tx = ex + desvio * Math.sin(perp);
        double ty = ey + desvio * Math.cos(perp);
        robo.irPara(tx, ty);

        // tiro
        double potencia = dist < 150 ? 3 : 1.5;
        if (robo.getGunHeat() == 0 && Math.abs(giroCanhao) < 10 && robo.getEnergy() > potencia) {
            robo.setFire(potencia);
        }

        robo.execute();
    }
}

class LidarAlisson implements Estrategia {

    enum FaseEstrategia {
        IR_PARA_BORDA,
        DAR_VOLTA,
        IR_PARA_CENTRO
    }

    enum Borda {
        CIMA(0),
        DIREITA(90),
        BAIXO(180),
        ESQUERDA(270);

        private final double rumo;

        Borda(double rumo) {
            this.rumo = rumo;
        }

        public double getRumo() {
            return rumo;
        }
    }

    private final double altura, largura;
    private final double bordas;

    private FaseEstrategia fase = FaseEstrategia.IR_PARA_BORDA;
    private Borda paredeAtual;

    private int numParedesAndadas = 0;
    private boolean andando = false;

    public LidarAlisson(BoomBoomBate robo) {
        altura = robo.getBattleFieldHeight();
        largura = robo.getBattleFieldWidth();
        bordas = robo.getSentryBorderSize() + 20;
    }

    @Override
    public void executar(BoomBoomBate robo) {

        if (fase == FaseEstrategia.IR_PARA_BORDA) {
            irAteBorda(robo);
        } else if (fase == FaseEstrategia.DAR_VOLTA) {
            darVolta(robo);
        } else if (fase == FaseEstrategia.IR_PARA_CENTRO) {
            irAoCentro(robo);
        }
        robo.execute();
    }

    private void irAteBorda(BoomBoomBate robo) {
        if (!andando) {
            double distanciaCima = altura - robo.getY();
            double distanciaBaixo = robo.getY();
            double distanciaDireita = largura - robo.getX();
            double distanciaEsquerda = robo.getX();

            double menor = Math.min(
                    Math.min(distanciaCima, distanciaBaixo),
                    Math.min(distanciaDireita, distanciaEsquerda));

            if (menor == distanciaCima) {
                paredeAtual = Borda.CIMA;
            } else if (menor == distanciaDireita) {
                paredeAtual = Borda.DIREITA;
            } else if (menor == distanciaBaixo) {
                paredeAtual = Borda.BAIXO;
            } else {
                paredeAtual = Borda.ESQUERDA;
            }

            if (!alinhar(robo, paredeAtual.getRumo())) {
                return;
            }

            robo.setAhead(Math.max(0, menor - bordas));
            andando = true;

        } else if (robo.getDistanceRemaining() == 0) {
            andando = false;
            fase = FaseEstrategia.DAR_VOLTA;
        }
    }

    private void darVolta(BoomBoomBate robo) {
        if (!andando) {
            if (!alinhar(robo, rumoDoTrecho(paredeAtual))) {
                return;
            }

            robo.setAhead(distanciaAteOCanto(robo));
            andando = true;

        } else if (robo.getDistanceRemaining() == 0) {
            andando = false;
            numParedesAndadas++;
            paredeAtual = proximaBorda(paredeAtual);

            if (numParedesAndadas >= 4) {
                fase = FaseEstrategia.IR_PARA_CENTRO;
            }
        }
    }

    private void irAoCentro(BoomBoomBate robo) {
        if (!andando) {
            robo.irParaCentro();
            andando = true;
        } else if (robo.getDistanceRemaining() == 0) {
            robo.finalizarAlisson();
        }
    }

    public void recalcular() {
        andando = false;
    }

    private Borda proximaBorda(Borda borda) {
        switch (borda) {
            case CIMA:
                return Borda.DIREITA;
            case DIREITA:
                return Borda.BAIXO;
            case BAIXO:
                return Borda.ESQUERDA;
            case ESQUERDA:
                return Borda.CIMA;
        }

        return Borda.CIMA;
    }

    private boolean alinhar(BoomBoomBate robo, double rumo) {
        double giro = normalRelativeAngleDegrees(rumo - robo.getHeading());
        if (Math.abs(giro) < 1) {
            return true;
        }
        robo.setTurnRight(giro);
        return false;
    }

    private double rumoDoTrecho(Borda borda) {
        if (borda == Borda.CIMA) {
            return 90;
        }

        if (borda == Borda.DIREITA) {
            return 180;
        }

        if (borda == Borda.BAIXO) {
            return 270;
        }

        return 0;
    }

    private double distanciaAteOCanto(BoomBoomBate robo) {
        double d;
        if (paredeAtual == Borda.CIMA) {
            d = (largura - bordas) - robo.getX();
        } else if (paredeAtual == Borda.DIREITA) {
            d = robo.getY() - bordas;
        } else if (paredeAtual == Borda.BAIXO) {
            d = robo.getX() - bordas;
        } else {
            d = (altura - bordas) - robo.getY();
        }
        return Math.max(0, d);
    }
}

public class BoomBoomBate extends AdvancedRobot {

    enum EstadoRobo {
        PROCURANDO,
        ATACANDO,
        FAZENDO_ALISSON
    }

    private int ngmNaMira = 0;
    private Estrategia estrategia;
    private int direcao = 1;
    private boolean alissonIdentificado = false;
    private boolean podeAtirar = false;
    private EstadoRobo estado = EstadoRobo.PROCURANDO;

    public void run() {

        setAdjustGunForRobotTurn(true);
        setAdjustRadarForGunTurn(true);
        setAdjustRadarForRobotTurn(true);
        setColors(Color.pink, Color.blue, Color.red);

        estrategia = new Procurar();

        while (true) {
            ngmNaMira++;
            if (estado != EstadoRobo.FAZENDO_ALISSON && ngmNaMira > 10) {
                estado = EstadoRobo.PROCURANDO;
                estrategia = new Procurar();
            }

            estrategia.executar(this);
        }
    }

    // quando acha um robo
    public void onScannedRobot(ScannedRobotEvent e) {
        String nomeRobo = e.getName();

        // se ver o alisson
        if (!alissonIdentificado && nomeRobo.toLowerCase().contains("alisson")) {
            alissonIdentificado = true;
            estado = EstadoRobo.FAZENDO_ALISSON;
            estrategia = new LidarAlisson(this);
            return;
        }

        // enquanto ta fazendo a volta no campo
        if (estado == EstadoRobo.FAZENDO_ALISSON && !podeAtirar) {
            return;
        }

        // não atira no borderguardS
        if (e.isSentryRobot()) {
            return;
        }

        // quado terminar a volta
        ngmNaMira = 0;

        if (estado != EstadoRobo.FAZENDO_ALISSON) {
            estado = EstadoRobo.ATACANDO;
            estrategia = new Atacar(e);
        }
    }

    // quanodo atiram nele
    public void onHitByBullet(HitByBulletEvent e) {
        if (podeAtirar || estado != EstadoRobo.FAZENDO_ALISSON) {
            inverterDirecao();
        }

    }

    // quando bate na parede
    public void onHitWall(HitWallEvent e) {
        if (podeAtirar || estado != EstadoRobo.FAZENDO_ALISSON) {
            irParaCentro();
        }
    }

    // quandp bate em um robo
    public void onHitRobot(HitRobotEvent e) {
        setBack(30);

        if (estado == EstadoRobo.FAZENDO_ALISSON && estrategia instanceof LidarAlisson) {
            LidarAlisson lidar = (LidarAlisson) estrategia;
            lidar.recalcular();
        }
    }

    public boolean naBorda() {
        double b = getSentryBorderSize() + 20;

        if (getX() < b || getX() > getBattleFieldWidth() - b || getY() < b || getY() > getBattleFieldHeight() - b) {
            return true;
        }
        return false;
    }

    public void irParaCentro() {
        irPara(getBattleFieldWidth() / 2, getBattleFieldHeight() / 2);
    }

    public void irPara(double x, double y) {

        double dx = x - getX();
        double dy = y - getY();

        double giro = normalRelativeAngleDegrees(Math.toDegrees(Math.atan2(dx, dy)) - getHeading());

        setTurnRight(giro);
        setAhead(Math.hypot(dx, dy));
    }

    public void finalizarAlisson() {
        podeAtirar = true;
        estado = EstadoRobo.PROCURANDO;
        estrategia = new Procurar();
    }

    // get e set
    public int getDirecao() {
        return direcao;
    }

    public void inverterDirecao() {
        direcao *= -1;
    }

}
