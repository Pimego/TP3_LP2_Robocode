package PacoteRoboTeste;

import robocode.*;
import java.awt.Color;

import static robocode.util.Utils.normalRelativeAngleDegrees;

interface Estrategia {
    void executar(RoboTeste robo);
}

class Procurar implements Estrategia {
    @Override
    public void executar(RoboTeste robo) {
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
    public void executar(RoboTeste robo) {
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

    private final double bordas;
    private int fase = 0;
    private final double altura, largura;
    // 0 cima, 1 direita, 2 baixo, 3 esquerda
    private int bordaAtual;
    // 0 vai pra borda, 1 dá a volta, 2 vai pro meio
    private int trechosFeitos = 0;
    private boolean andando = false;

    public LidarAlisson(RoboTeste robo) {
        altura = robo.getBattleFieldHeight();
        largura = robo.getBattleFieldWidth();
        bordas = robo.getSentryBorderSize() + 20;
    }

    @Override
    public void executar(RoboTeste robo) {
        

        if (fase == 0) {
            irAteBorda(robo);
        } else if (fase == 1) {
            darVolta(robo);
        } else if (fase == 2) {
            irAoCentro(robo);
        }
        robo.execute();
    }

    public void recalcular() {
        andando = false;
    }

    private void irAteBorda(RoboTeste robo) {
        if (!andando) {
            double distanciaCima = altura - robo.getY();
            double distanciaBaixo = robo.getY();
            double distanciaDireita = largura - robo.getX();
            double distanciaEsquerda = robo.getX();

            double menor = Math.min(
                    Math.min(distanciaCima, distanciaBaixo),
                    Math.min(distanciaDireita, distanciaEsquerda));

            double rumoDaParede;
            if (menor == distanciaCima) {
                bordaAtual = 0;
                rumoDaParede = 0;
            } else if (menor == distanciaDireita) {
                bordaAtual = 1;
                rumoDaParede = 90;
            } else if (menor == distanciaBaixo) {
                bordaAtual = 2;
                rumoDaParede = 180;
            } else {
                bordaAtual = 3;
                rumoDaParede = 270;
            }

            if (!alinhar(robo, rumoDaParede)) {
                return;
            }

            robo.setAhead(Math.max(0, menor - bordas));
            andando = true;

        } else if (robo.getDistanceRemaining() == 0) {
            andando = false;
            fase = 1;
        }
    }

    private void darVolta(RoboTeste robo) {
        if (!andando) {
            if (!alinhar(robo, rumoDoTrecho(bordaAtual))) {
                return;
            }

            robo.setAhead(distanciaAteOCanto(robo));
            andando = true;

        } else if (robo.getDistanceRemaining() == 0) {
            andando = false;
            trechosFeitos++;
            bordaAtual = (bordaAtual + 1) % 4;

            if (trechosFeitos >= 4) {
                fase = 2;
            }
        }
    }

    private void irAoCentro(RoboTeste robo) {
        if (!andando) {
            robo.irParaCentro();
            andando = true;
        } else if (robo.getDistanceRemaining() == 0) {
            robo.setPodeAtirar(true);
            robo.setManobraAlisson(false);
            robo.setEstrategia(new Procurar());
        }
    }

    // faz ele girar 
    private boolean alinhar(RoboTeste robo, double rumo) {
        double giro = normalRelativeAngleDegrees(rumo - robo.getHeading());
        if (Math.abs(giro) < 1) {
            return true;
        }
        robo.setTurnRight(giro);
        return false;
    }

    private double rumoDoTrecho(int borda) {
        if (borda == 0) {
            // vai pra direita
            return 90;
        }
        if (borda == 1) {
            // desce
            return 180;
        }
        if (borda == 2) {
            // esquerda
            return 270;
        }
        // sobe
        return 0;
    }

    private double distanciaAteOCanto(RoboTeste robo) {
        double d;
        if (bordaAtual == 0) {
            d = (largura - bordas) - robo.getX();
        } else if (bordaAtual == 1) {
            d = robo.getY() - bordas;
        } else if (bordaAtual == 2) {
            d = robo.getX() - bordas;
        } else {
            d = (altura - bordas) - robo.getY();
        }
        return Math.max(0, d);
    }
}

public class RoboTeste extends AdvancedRobot {

    private int ngmNaMira = 0;
    private Estrategia estrategia;
    private int direcao = 1;
    private boolean manobraAlisson = false;
    private boolean alissonIdentificado = false;
    private boolean podeAtirar = false;

    public void run() {

        setAdjustGunForRobotTurn(true);
        setAdjustRadarForGunTurn(true);
        setAdjustRadarForRobotTurn(true);
        setColors(Color.red, Color.blue, Color.green);

        estrategia = new Procurar();

        while (true) {
            ngmNaMira++;
            if (!manobraAlisson && ngmNaMira > 10) {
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
            manobraAlisson = true;
            estrategia = new LidarAlisson(this);
            return;
        }

        // enquanto ta fazendo a volta no campo
        if (manobraAlisson && !podeAtirar) {
            return;
        }

        // não atira no borderguard
        if (e.isSentryRobot()) {
            return;
        }

        // quado terminar a volta
        ngmNaMira = 0;

        if (!manobraAlisson) {
            estrategia = new Atacar(e);
        }
    }

    // quanodo atiram nele
    public void onHitByBullet(HitByBulletEvent e) {
        if (podeAtirar || !manobraAlisson) {
            inverterDirecao();
        }

    }

    // quando bate na parede
    public void onHitWall(HitWallEvent e) {
        if (podeAtirar || !manobraAlisson) {
            irParaCentro();
        }
    }

    // quandp bate em um robo
    public void onHitRobot(HitRobotEvent e) {
        setBack(30);
        if (manobraAlisson && estrategia instanceof LidarAlisson) {
            LidarAlisson lidar = (LidarAlisson) estrategia;
            lidar.recalcular();
        }
    }



    public boolean naBorda() { // Evita a borda do boder guard
        double b = getSentryBorderSize() + 20;

        if(getX() < b || getX() > getBattleFieldWidth() - b || getY() < b || getY() > getBattleFieldHeight() - b){
            return true;
        }
        return false;
    }

    public void irParaCentro() { // volta pro centro
        irPara(getBattleFieldWidth() / 2, getBattleFieldHeight() / 2);
    }

    public void irPara(double x, double y) {
    
        double dx = x - getX();
        double dy = y - getY();

        double giro = normalRelativeAngleDegrees(Math.toDegrees(Math.atan2(dx, dy)) - getHeading());
        
        setTurnRight(giro);
        setAhead(Math.hypot(dx, dy));
    }

    //get e set
    public int getDirecao() {
        return direcao;
    }
    public void inverterDirecao() {
        direcao *= -1;
    }
    public void setEstrategia(Estrategia estrategia) {
        this.estrategia = estrategia;
    }
    public void setManobraAlisson(boolean manobraAlisson) {
        this.manobraAlisson = manobraAlisson;
    }
    public void setPodeAtirar(boolean podeAtirar) {
        this.podeAtirar = podeAtirar;
    }
}
