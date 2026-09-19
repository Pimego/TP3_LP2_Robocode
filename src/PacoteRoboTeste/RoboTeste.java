package PacoteRoboTeste;

import robocode.*;
import java.awt.Color;

import static robocode.util.Utils.normalRelativeAngleDegrees;

interface Estrategia {
    void executar(RoboTeste robo);
}

public class RoboTeste extends AdvancedRobot {

    private static final String alvo = "alisson";

    private int ngmNaMira = 0;
    private Estrategia estrategia;
    private int direcao = 1;

    private boolean manobraAlisson = false;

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
    //quando acha um robo
    public void onScannedRobot(ScannedRobotEvent e) {
        String nomeRobo = e.getName();

        //se ver o alisson
        if (!manobraAlisson && nomeRobo.toLowerCase().contains(alvo.toLowerCase())) {
            manobraAlisson = true;
            estrategia = new LidarAlisson(this);
            return;
        }

        //enquanto ta fazendo a volta no campo
        if (manobraAlisson && !podeAtirar) {
            return;
        }

        //quado terminar a volta
        ngmNaMira = 0;
        if (!manobraAlisson) {
            estrategia = new Atacar();
        }
        //não atira no borderguard
        if (e.isSentryRobot()) {
            return;
        }

        double abs = getHeading() + e.getBearing();
        double giroCanhao = normalRelativeAngleDegrees(abs - getGunHeading());
        double giroRadar = normalRelativeAngleDegrees(abs - getRadarHeading());
        double dist = e.getDistance();
        double rad = Math.toRadians(abs);

        // canhão
        setTurnGunRight(giroCanhao);

        // radar trava no alvo
        double extra = Math.min(45, Math.toDegrees(Math.atan(36.0 / Math.max(dist, 1))));
        setTurnRadarRight(giroRadar + (giroRadar >= 0 ? extra : -extra));

        // movimento
        double ex = getX() + dist * Math.sin(rad);
        double ey = getY() + dist * Math.cos(rad);
        if (dist > 130) {
            irPara(ex - 100 * Math.sin(rad), ey - 100 * Math.cos(rad));
        } else {
            double t = Math.toRadians(abs + 90 * direcao);
            if (irPara(getX() + 100 * Math.sin(t), getY() + 100 * Math.cos(t))) {
                inverterDirecao(); 
            }
        }

        // tiro
        double potencia = dist < 150 ? 3 : 1.5;
        if (getGunHeat() == 0 && Math.abs(giroCanhao) < 10 && getEnergy() > potencia) {
            setFire(potencia);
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
    //quandp bate em um robo
    public void onHitRobot(HitRobotEvent e) {
        setBack(30);
        if (manobraAlisson && !podeAtirar && estrategia instanceof LidarAlisson) {
            ((LidarAlisson) estrategia).recalcular();
        }
    }

    public int getDirecao() {
        return direcao;
    }

    public void inverterDirecao() {
        direcao *= -1;
    }

    public void liberarAtaque() {
        podeAtirar = true;
        estrategia = new Atacar();
    }

    public boolean naBorda() { //Evita a borda do boder guard
        double b = getSentryBorderSize() + 20;
        return getX() < b || getX() > getBattleFieldWidth() - b
            || getY() < b || getY() > getBattleFieldHeight() - b;
    }

    public void irParaCentro() { //volta pro centro
        irPara(getBattleFieldWidth() / 2, getBattleFieldHeight() / 2);
    }



    public boolean irPara(double x, double y) {
        double m = getSentryBorderSize() + 30;
        double cx = Math.max(m, Math.min(getBattleFieldWidth() - m, x));
        double cy = Math.max(m, Math.min(getBattleFieldHeight() - m, y));

        double dx = cx - getX(), dy = cy - getY();
        double giro = normalRelativeAngleDegrees(Math.toDegrees(Math.atan2(dx, dy)) - getHeading());
        int sentido = 1;
        if (Math.abs(giro) > 90) {          // mais perto de ir de ré
            giro = normalRelativeAngleDegrees(giro + 180);
            sentido = -1;
        }
        setTurnRight(giro);
        // se estiver muito desalinhado, freia para girar antes de correr
        setAhead(Math.abs(giro) > 60 ? 0 : sentido * Math.hypot(dx, dy));
        return cx != x || cy != y;
    }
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
    @Override
    public void executar(RoboTeste robo) {
        if (robo.naBorda()) {
            robo.irParaCentro();
        }
        robo.execute();
    }
}

class LidarAlisson implements Estrategia {

    private static double bordas;
    //0 vai pra borda, 1 dá a volta, 2 vai pro meio, 3 pode atacar
    private int fase = 0;
    private final double altura, largura;
    //0 cima, 1 direita, 2 baixo, 3 esquerda
    private int bordaAtual;
    private int trechosFeitos = 0;
    private boolean andando = false;

    public LidarAlisson(RoboTeste robo) {
        altura = robo.getBattleFieldHeight();
        largura = robo.getBattleFieldWidth();
        bordas = robo.getSentryBorderSize() + 50;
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
            double dx = (largura / 2) - robo.getX();
            double dy = (altura / 2) - robo.getY();

            double rumo = Math.toDegrees(Math.atan2(dx, dy));
            if (!alinhar(robo, rumo)) {
                return;
            }

            robo.setAhead(Math.hypot(dx, dy));
            andando = true;

        } else if (robo.getDistanceRemaining() == 0) {
            fase = 3;
            robo.liberarAtaque(); 
        }
    }

    //faz ele girar alinhado sem fazer curva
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
            //vai pra direita
            return 90;  
        }
        if (borda == 1){
            //desce
            return 180;  
        } 
        if (borda == 2){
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