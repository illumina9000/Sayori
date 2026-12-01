package ddlc.yuri.modules.impl.render;

import ddlc.yuri.api.events.annotations.EventHook;
import ddlc.yuri.api.events.impl.player.KillEvent;
import ddlc.yuri.api.events.impl.player.PlayerDamageEvent;
import ddlc.yuri.api.events.impl.player.PlayerDeathEvent;
import ddlc.yuri.api.events.impl.render.Render2DEvent;
import ddlc.yuri.api.events.impl.render.Shader2DEvent;
import ddlc.yuri.api.properties.Property;
import ddlc.yuri.modules.Module;
import ddlc.yuri.modules.ModuleCategory;
import ddlc.yuri.modules.ModuleInfo;
import ddlc.yuri.utils.misc.IMinecraft;
import ddlc.yuri.utils.render.DragUtils;
import ddlc.yuri.utils.render.RoundedUtils;
import ddlc.yuri.utils.render.adapters.FontAdapter;
import ddlc.yuri.utils.render.glass.LiquidGlass;
import java.awt.Color;
import java.util.ArrayDeque;
import java.util.Deque;
import java.util.Random;
import net.minecraft.client.gui.ScaledResolution;
import net.minecraft.util.ResourceLocation;

/**
 * Sayori keeps you company: a portrait and a little text box that react to kills, hits, deaths and
 * quiet moments. (Class / drag key keep their old names so saved positions still apply.)
 */
@ModuleInfo(label="Sayori Chat", description="Displays Sayori reacting to your actions in real time.", category=ModuleCategory.RENDER)
public class YuriChatModule
extends Module
implements IMinecraft {
    public final Property<Boolean> useCustomFont = new Property<Boolean>("Use Custom Font", true);
    private static final String KEY = "YuriChat";
    private static final float PORTRAIT_SIZE = 112.0f;
    private static final float PORTRAIT_HEIGHT = 140.0f;
    // the text box tucks over her waist, never her face
    private static final float BOX_OVERLAP = 12.0f;
    private static final float MIN_TEXTBOX_WIDTH = 214.0f;
    private static final float TEXTBOX_HEIGHT = 48.0f;
    private final DragUtils.DraggableComponent component = new DragUtils.DraggableComponent(20.0, 20.0);
    private final Deque<Message> messages = new ArrayDeque<Message>();
    private final Random random = new Random();
    // her expressions: big smile (default, kills), gentle smile (idle chatter), startled (hit), scared (death)
    private final ResourceLocation happy = new ResourceLocation("yuri/gui/sayori.png");
    private final ResourceLocation calm = new ResourceLocation("yuri/gui/sayori_calm.png");
    private final ResourceLocation worried = new ResourceLocation("yuri/gui/sayori_worried.png");
    private final ResourceLocation scared = new ResourceLocation("yuri/gui/sayori_scared.png");
    private static final int HAPPY = 0;
    private static final int CALM = 1;
    private static final int WORRIED = 2;
    private static final int SCARED = 3;
    private final ResourceLocation textbox = new ResourceLocation("yuri/gui/textbox.png");
    private final ResourceLocation yuri = new ResourceLocation("yuri/gui/yuri_logo.png");
    private long lastIdleCheck = 0L;
    private int kills = 0;

    // Classic UI style: the original Yuri companion, unchanged
    private static final String[] YURI_START_MESSAGES = new String[]{"...Oh. You're here. I was just reading...", "A-Ah... hello. I'll stay here with you for a while.", "I brought some tea... and my thoughts. If that's alright.", "You came back... I was hoping you would.", "I saved a page for you, in case you wanted to talk about it.", "Mm... I didn't hear you approach. You're quiet today.", "I was rereading a passage... it made me think of you, actually.", "It's a bit dim in here. I like it that way, though.", "I wasn't expecting company. Not that I mind.", "Stay as long as you like. I don't have anywhere else to be.", "I picked out a book for later... just in case there's time.", "The room feels different when you're in it.", "I was hoping today wouldn't be as quiet as yesterday.", "You always seem to arrive right when I need the company.", "I made extra tea, actually. I suppose I hoped you'd come.", "The club felt too loud today. I'm glad you're quieter.", "Sayori asked about you again during the meeting.", "I brought one of my poems... though I'm not sure it's ready to be shared.", "Natsuki was arguing about manga again. I tuned it out, mostly.", "Monika ran the meeting a little strangely today. I didn't think much of it.", "I picked this spot because it reminded me of the clubroom, somehow."};
    private static final String[] YURI_KILL_MESSAGES_GENERIC = new String[]{"Careful... the sight of conflict makes my heart race.", "A swift resolution... almost poetic in a strange way.", "That was rather intense, wasn't it?", "You handle your blade with such singular focus...", "I... shouldn't enjoy watching that as much as I do.", "There's a certain elegance to how decisively you finish things.", "My pulse hasn't slowed down yet... how strange.", "I felt that more than I expected to.", "You didn't even hesitate. I noticed.", "It's over so quickly... I almost missed it.", "I keep watching your hands after moments like that.", "Something about your composure right now is unsettling. In a good way.", "You make it look effortless. I wonder if it is.", "I should look away... I don't, though.", "That was almost too clean. It's a little frightening.", "I wonder what goes through your mind in that instant.", "You're breathing steady. I'm not sure I am.", "There's a quiet after that, isn't there? I like it.", "I don't think I'll ever get used to watching you do that.", "Efficient. Precise. Very... you.", "It reminds me of the sharper poems I write... the ones I don't share.", "Natsuki would probably scream. I'm strangely calm about it.", "This is the kind of focus I wish I had during club meetings.", "I don't think Sayori could stomach watching this."};
    private static final String[] YURI_KILL_MESSAGES_MILESTONE = new String[]{"You are remarkably relentless today...", "So much intensity... it's getting hard to breathe.", "Is it strange that I find this focus of yours captivating?", "You haven't stopped once. I've been counting.", "I don't think I've seen you this focused before.", "There's something almost frightening about your consistency right now.", "I keep losing track of how many that makes.", "You're not even tired, are you?", "This version of you is... a lot to take in.", "I should probably look away by now. I haven't.", "It's like watching a different person entirely.", "I wonder if you even notice how far you've gone.", "This is worse than the darkest thing I've ever put into a poem.", "I don't think even Monika could plan for a day like this."};
    private static final String[] YURI_DAMAGE_MESSAGES = new String[]{"Ah! Please be careful... my chest hurts just watching.", "D-Don't let them hurt you... I wouldn't like that at all.", "Are you alright? Take a breath... stay calm.", "That looked like it hurt. Please tell me you're fine.", "I flinched more than you did, I think.", "You're still standing... that's something, at least.", "Please don't push yourself past what you can handle.", "I don't like seeing you like this.", "Careful now... I can't do anything from here but worry.", "That was closer than I'd have liked.", "Stay steady... you're doing fine.", "I wish I could do something more than just watch.", "You looked like you felt that one.", "Please, just... be a little more careful.", "My hands are shaking a little. Yours had better not be.", "I felt my chest tighten the way it does before I write something too honest.", "Sayori would be crying by now. I'm trying to stay steady for you."};
    private static final String[] YURI_DEATH_MESSAGES = new String[]{"No...! Please don't leave me here alone...", "Everything just went dark... are you okay?", "I felt that... it hurt so much.", "You're coming back, right? Please say you're coming back.", "I don't know what to do with myself when that happens.", "That was too much... I don't want to see that again.", "Please... don't do that to me.", "I was watching and I couldn't do anything at all.", "It's quiet now. I don't like this kind of quiet.", "Come back soon. I'll be right here.", "I hate that feeling... like everything just stopped.", "You'll be alright. You have to be.", "I'd write a poem about this if I could stop my hands from shaking.", "Don't make me tell the others about this. Please just come back."};
    private static final String[] YURI_IDLE_MESSAGES = new String[]{"The atmosphere feels so heavy... I love it.", "I was thinking about a book I read recently... it was quite dark.", "Do you ever feel a strange urge to just... sink into a story?", "I brewed some jasmine tea... I wish I could share it with you.", "Your presence is... comforting. I hope I'm not being too distracting.", "Sometimes, the quiet moments feel more intense than the action.", "I heard something about this.. Baby Boy?? I don't know what it is, but it sounds intriguing.", "I've been meaning to ask what you're thinking about, but I never do.", "It's peaceful like this. I don't mind the silence between us.", "I found a passage earlier that I think you'd like. Remind me to show you.", "Do you ever lose track of time the way I do?", "I like watching you focus on something. It's calming, somehow.", "I wonder what kind of stories you'd write, if you ever tried.", "There's a particular kind of stillness I only feel around you.", "I should probably read more, but I keep getting distracted lately.", "You don't talk much, but I don't mind filling the silence.", "I keep this book nearby just in case there's a lull like this.", "Sometimes I forget how much time has passed while you're here.", "I wonder if you notice the little things I do for you.", "It's strange how comfortable silence can feel with the right person.", "I was going to say something, but I think I'll just enjoy this instead.", "Do you ever feel like everything else fades out when you're focused?", "I like it when things get quiet like this. It feels honest.", "I keep this corner of the room just for moments like this.", "You wouldn't mind if I stayed a while longer, would you?", "Club activities felt so hollow today without you there.", "Sayori keeps asking why I've been in a better mood lately. I don't tell her why.", "Natsuki's cupcakes were fine, I suppose. I was thinking about you the whole time, though.", "Monika mentioned starting a new club activity next week. I wasn't really listening."};
    private static final String[] START_MESSAGES = new String[]{
        "Heeey! You're here! I was starting to get bored~",
        "Ehehe, I saved you a spot! It's right here, next to me!",
        "Good morning! ...Wait, is it morning? Doesn't matter, hi!",
        "Okay okay okay, I'm ready! Let's have a good day today!",
        "I brought snacks! ...I may have eaten some on the way.",
        "You came! Yay! Today's gonna be a fun one, I can feel it!",
        "I overslept again, but I made it! Ahaha... don't tell anyone.",
        "Hi hi! I promise I'll cheer extra loud for you today!",
        "Natsuki said I'd get bored watching you. She was wrong!",
        "I told Monika I'd be busy today. Busy being your cheer squad!",
        "Yuri lent me a book, but this is way more exciting!",
        "Let's make today a happy one, okay? Pinky promise!",
        "I was humming to myself and then you showed up! Perfect timing!",
        "Is it okay if I just hang out here with you for a while?"
    };
    private static final String[] FIRST_KILL = new String[]{
        "Whoa! You got them! That was so cool!",
        "First one down! Ehehe, I knew you could do it!",
        "Yay! ...Wait, should I be cheering for that? Yay anyway!"
    };
    private static final String[] KILL_MESSAGES = new String[]{
        "Nice one! You're super good at this!",
        "Ehehe, you didn't even break a sweat!",
        "Woooow! Can you teach me that someday?",
        "That was fast! I blinked and missed it!",
        "Go go go! You're on a roll!",
        "You make it look so easy. Is it easy? It looks easy!",
        "I'd give you a cookie for that. If I hadn't eaten them all.",
        "Hehe, I'm gonna tell everyone at the club how cool you were!",
        "You look so focused! It's kinda inspiring, actually.",
        "Another one! I'm clapping, you just can't hear it!",
        "That one didn't stand a chance! Ehehe~",
        "Natsuki would pretend not to be impressed. I'm totally impressed!",
        "Monika says practice makes perfect. You must practice a lot!",
        "Woohoo! Victory snack break? No? Okay, later!"
    };
    private static final String[] KILL_MILESTONES = new String[]{
        "That's like... a lot of them! I lost count, ehehe.",
        "You're unstoppable today! I'm so proud of you!",
        "Okay, you're officially the coolest person I know.",
        "Wow, you haven't slowed down at all! Don't forget to breathe!",
        "Is this a streak? It's totally a streak! Keep going!",
        "I should make you a little medal. A cookie medal!",
        "I think you're having the best day ever. That makes me happy too!",
        "Even Yuri would look up from her book for this one!"
    };
    private static final String[] DAMAGE_MESSAGES = new String[]{
        "Ow ow ow! Are you okay?!",
        "Hey! Be careful! I don't like seeing you get hurt!",
        "Eek! That looked like it stung...",
        "Shake it off! You've got this, I believe in you!",
        "Don't worry, everybody gets bonked sometimes!",
        "Careful! Watch out behind you! ...Or in front! Somewhere!",
        "Hang in there! I'm right here with you!",
        "Ack! Take a deep breath, okay? You're doing great.",
        "That's okay! Just a little scratch. Right? Right??"
    };
    private static final String[] DEATH_MESSAGES = new String[]{
        "Oh no! Are you okay?! Come back, come back!",
        "Hey... it's okay. Everyone has bad moments. You'll get them next time!",
        "Nooo! ...Okay, deep breath. We'll try again together!",
        "That wasn't your fault! I'm still really proud of you.",
        "Don't be sad, okay? I'll still be right here when you get back.",
        "Ahh, that was so close! You'll totally get it next time!",
        "It's fine, it's fine! Let's just shake it off and smile!",
        "I'm not worried. You always get back up. That's what I like about you!"
    };
    private static final String[] IDLE_MESSAGES = new String[]{
        "Hmm hmm hmm~ Sorry, I'm humming again.",
        "Do you think there's a game where you just eat cookies? I'd be so good at it.",
        "I wonder what everyone at the club is doing right now...",
        "It's nice just hanging out like this. No pressure, just fun!",
        "Ehehe, I almost fell asleep there. Don't tell anyone!",
        "I tried writing a poem about the sky today. It was mostly about clouds.",
        "Have you eaten today? Don't forget to eat! Snacks count!",
        "If you ever feel down, you can always talk to me, okay?",
        "I like when the days are sunny. Even the cloudy ones, though!",
        "Natsuki promised she'd bake cupcakes tomorrow. I can't wait!",
        "Monika keeps asking me to write more poems. Maybe one about you?",
        "Yuri showed me a really scary book. I only read the first page...",
        "You know what? You're doing really great. I mean it!",
        "Hey, hey. Smile! Just for a second. ...See? Better!",
        "I always forget my lunch. Then I remember it's in my bag. Ehehe.",
        "Is it weird that I like watching you play? It's relaxing!",
        "Let's take a tiny stretch break. Arms up! ...Okay, back to it!",
        "I should probably clean my room. Maybe tomorrow. Or the day after.",
        "Do you ever just stare at the clouds and give them names? That one's Gerald.",
        "I tried to bake cookies once. The smoke alarm had opinions.",
        "Hehe, you've got a really focused face right now. It's cute!",
        "I wonder if the sheep here get lonely. Maybe we should visit them.",
        "Remind me to water my plants later! ...Actually, remind me tomorrow too.",
        "Okay, new rule: every time you find diamonds, we celebrate. With snacks.",
        "Monika says I should be more organized. I made a list! I lost the list.",
        "I like this song that's playing in my head right now. La la laaa~",
        "If I could build anything here, it'd be a giant pancake house.",
        "You know, it's okay to take breaks. Even heroes need naps!",
        "Natsuki called me an airhead today. I think she meant it nicely. Probably.",
        "Is it lunchtime yet? It feels like it should always be lunchtime.",
        "I'm really glad we're friends. Just wanted you to know that!",
        "Sometimes I count the blocks while you play. I always lose count at, um, seven.",
        "Ooh, what's over there? ...Nothing? Okay! Still exciting!",
        "Yuri says rain is poetic. I say rain means puddles. Both are good!",
        "When this is over, wanna go get ice cream? Virtually? Hehe.",
        "I practiced a poem in the mirror today. The mirror loved it.",
        "Don't forget to drink some water, okay? I'm watching! Lovingly!",
        "I think the creepers just want hugs. Very explosive hugs.",
        "Morning walks are the best. Well, afternoon walks. I wake up late.",
        "I'm humming the club song again. We don't have a club song. Now we do!",
        "You're doing so well. Seriously! I'd give you a gold star sticker.",
        "Can we name a pet chicken here? I vote for Sir Clucksalot.",
        "My favorite color is pink. Or red. Or whatever color the sunset is today!",
        "Ehehe, I just realized I've been smiling this whole time.",
        "I bet you'd write a really nice poem. You should try it sometime!",
        "Is it weird that the sound of rain makes me sleepy? Zzz... wait, I'm up!",
        "If you get lost, just follow the sun! Or the moon. Or me!",
        "I'm saving all my happy thoughts for you today. I have lots!"
    };

    public YuriChatModule() {
        // a bit smaller than natural size by default; resize with the corner handle in chat
        this.component.setScale(0.75);
        DragUtils.registerComponent(KEY, this.component);
    }

    private static boolean classic() {
        return !ClickGUIModule.liquidGlass();
    }

    /** Name shown in the GUI / module lists: Yuri Chat in the Classic style. (Config key stays "Sayori Chat".) */
    public static String displayName(Module module) {
        if (module instanceof YuriChatModule && classic()) {
            return "Yuri Chat";
        }
        return module.getLabel();
    }

    public static String displayDescription(Module module) {
        if (module instanceof YuriChatModule && classic()) {
            return "Displays Yuri reacting to your actions in real time.";
        }
        return module.getDescription();
    }

    @Override
    public void onEnable() {
        this.kills = 0;
        this.messages.clear();
        this.lastIdleCheck = System.currentTimeMillis();
        this.pushMessage(this.pick(classic() ? YURI_START_MESSAGES : START_MESSAGES), 7000L, HAPPY);
    }

    @Override
    public void onDisable() {
        this.messages.clear();
    }

    private String pick(String[] lines) {
        return lines[this.random.nextInt(lines.length)];
    }

    @EventHook
    public void onKill(KillEvent event) {
        ++this.kills;
        if (this.kills == 1) {
            this.pushMessage(classic() ? "Y-You took them down... so efficiently." : this.pick(FIRST_KILL), 7000L, HAPPY);
        } else if (this.kills % 5 == 0) {
            this.pushMessage(this.pick(classic() ? YURI_KILL_MESSAGES_MILESTONE : KILL_MILESTONES), 8000L, HAPPY);
        } else {
            this.pushMessage(this.pick(classic() ? YURI_KILL_MESSAGES_GENERIC : KILL_MESSAGES), 6000L, HAPPY);
        }
    }

    @EventHook
    public void onDamage(PlayerDamageEvent event) {
        if (this.random.nextFloat() < 0.4f) {
            this.pushMessage(this.pick(classic() ? YURI_DAMAGE_MESSAGES : DAMAGE_MESSAGES), 6000L, WORRIED);
        }
    }

    @EventHook
    public void onDeath(PlayerDeathEvent event) {
        this.pushMessage(this.pick(classic() ? YURI_DEATH_MESSAGES : DEATH_MESSAGES), 9000L, SCARED);
    }

    private void pushMessage(String text, long lifetimeMs, int mood) {
        this.messages.clear();
        this.messages.addLast(new Message(text, System.currentTimeMillis(), lifetimeMs, mood));
    }

    @EventHook
    public void onRender2D(Render2DEvent event) {
        this.render(false);
    }

    @EventHook
    public void onShader2D(Shader2DEvent event) {
        if (ClickGUIModule.liquidGlass()) {
            return;
        }
        this.render(true);
    }

    private void render(boolean shaderPass) {
        DragUtils.begin(this.component);
        try {
            this.renderScaled(shaderPass);
        } finally {
            DragUtils.end();
        }
    }

    private void renderClassic(FontAdapter font, Message activeMessage) {
        float calculatedTextboxWidth = 214.0f;
        if (activeMessage != null) {
            calculatedTextboxWidth = Math.max(214.0f, font.width(activeMessage.text) + 24.0f);
        }
        float totalWidth = Math.max(128.0f, calculatedTextboxWidth) + 12.0f;
        float totalHeight = 124.0f;
        this.component.setWidth(totalWidth);
        this.component.setHeight(totalHeight);
        float[] pos = this.clampPosition(totalWidth, totalHeight);
        float renderX = pos[0] + 6.0f;
        float logoY = pos[1] + 6.0f;
        float textboxY = logoY + 48.0f + 32.0f;
        float textboxX = renderX + Math.max(0.0f, (128.0f - calculatedTextboxWidth) / 2.0f);
        float logoX = textboxX + calculatedTextboxWidth / 2.0f - 64.0f;
        RoundedUtils.drawImage(this.yuri, logoX, logoY, 128.0f, 128.0f);
        RoundedUtils.drawImage(this.textbox, textboxX, textboxY, calculatedTextboxWidth, 48.0f);
        if (activeMessage != null) {
            font.draw(activeMessage.text, textboxX + 12.0f, textboxY + 24.0f - font.height() / 2.0f, new Color(245, 240, 250).getRGB());
        }
    }

    private float[] clampPosition(float totalWidth, float totalHeight) {
        ScaledResolution sr = new ScaledResolution(mc);
        float s = (float)this.component.getScale();
        float x = (float)this.component.getX();
        float y = (float)this.component.getY();
        float maxX = (float)sr.getScaledWidth() - totalWidth * s;
        float maxY = (float)sr.getScaledHeight() - totalHeight * s;
        if (x > maxX) {
            x = Math.max(0.0f, maxX);
            this.component.setX(x);
        }
        if (x < 0.0f) {
            x = 0.0f;
            this.component.setX(0.0);
        }
        if (y > maxY) {
            y = Math.max(0.0f, maxY);
            this.component.setY(y);
        }
        if (y < 0.0f) {
            y = 0.0f;
            this.component.setY(0.0);
        }
        return new float[]{x, y};
    }

    private void renderScaled(boolean shaderPass) {
        FontAdapter font;
        long now = System.currentTimeMillis();
        this.messages.removeIf(m -> now - m.time >= m.lifetimeMs);
        if (this.messages.isEmpty() && now - this.lastIdleCheck > 12000L) {
            this.lastIdleCheck = now;
            if (this.random.nextFloat() < 0.5f) {
                this.pushMessage(this.pick(classic() ? YURI_IDLE_MESSAGES : IDLE_MESSAGES), 7500L, CALM);
            }
        }
        if ((font = FontAdapter.of("sf", 15, this.useCustomFont.getValue())) == null) {
            return;
        }
        if (classic()) {
            this.renderClassic(font, this.messages.peekFirst());
            return;
        }
        float boxWidth = MIN_TEXTBOX_WIDTH;
        Message active = this.messages.peekFirst();
        if (active != null) {
            boxWidth = Math.max(MIN_TEXTBOX_WIDTH, font.width(active.text) + 24.0f);
        }
        float totalWidth = Math.max(PORTRAIT_SIZE, boxWidth) + 12.0f;
        float totalHeight = 6.0f + PORTRAIT_HEIGHT - BOX_OVERLAP + TEXTBOX_HEIGHT + 6.0f;
        this.component.setWidth(totalWidth);
        this.component.setHeight(totalHeight);
        float[] pos = this.clampPosition(totalWidth, totalHeight);
        float x = pos[0];
        float y = pos[1];
        float renderX = x + 6.0f;
        float portraitY = y + 6.0f;
        float boxY = portraitY + PORTRAIT_HEIGHT - BOX_OVERLAP;
        float boxX = renderX + Math.max(0.0f, (PORTRAIT_SIZE - boxWidth) / 2.0f);
        float portraitX = boxX + boxWidth / 2.0f - PORTRAIT_SIZE / 2.0f;
        if (shaderPass) {
            RoundedUtils.drawImage(this.textbox, boxX, boxY, boxWidth, TEXTBOX_HEIGHT);
            return;
        }
        // between lines she rests on her gentle smile
        int mood = active != null ? active.mood : CALM;
        ResourceLocation face = mood == SCARED ? this.scared : (mood == WORRIED ? this.worried : (mood == CALM ? this.calm : this.happy));
        RoundedUtils.drawImage(face, portraitX, portraitY, PORTRAIT_SIZE, PORTRAIT_HEIGHT);
        if (ClickGUIModule.liquidGlass()) {
            LiquidGlass.surface(boxX, boxY, boxWidth, TEXTBOX_HEIGHT, 16.0f, 1.0f);
            if (active != null) {
                font.draw(active.text, boxX + 12.0f, boxY + TEXTBOX_HEIGHT / 2.0f - font.height() / 2.0f, -1);
            }
            return;
        }
        RoundedUtils.drawImage(this.textbox, boxX, boxY, boxWidth, TEXTBOX_HEIGHT);
        if (active != null) {
            font.draw(active.text, boxX + 12.0f, boxY + TEXTBOX_HEIGHT / 2.0f - font.height() / 2.0f, new Color(245, 240, 250).getRGB());
        }
    }

    private static class Message {
        final String text;
        final long time;
        final long lifetimeMs;
        final int mood;

        Message(String text, long time, long lifetimeMs, int mood) {
            this.text = text;
            this.time = time;
            this.lifetimeMs = lifetimeMs;
            this.mood = mood;
        }
    }
}
