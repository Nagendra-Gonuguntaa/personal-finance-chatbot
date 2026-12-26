package dev.billchat;

import java.util.List;

/**
 * Everything the chatbot needs from an AI model. The rest of the code only knows this interface, so changing the
 * model means writing one new class, and tests can use a stand-in that costs nothing.
 */
public interface BillAi {

    /** Picks the four details out of a bill's text. */
    RawDetails readDetails(String billText);

    /** Copies out the text of a photographed bill, or reports that the photo can't be read. */
    PhotoText readPhoto(byte[] jpeg);

    /** Works out which stored bill and which detail a question is about. */
    QuestionRoute route(String question, List<Bill> bills);

    /** Words an answer from one fact that has already been looked up. */
    String writeAnswer(String question, String fact);

    /** Answers from passages of one bill, each labelled with its biller, with the words it relied on. */
    PassageAnswer answerFromPassages(String question, List<String> passages);
}
