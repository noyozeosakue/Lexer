package PlainEnglish;

import PlainEnglish.AST.*;

import java.util.LinkedList;
import java.util.Optional;

public class PlainEnglishParser {
    public PlainEnglishParser(LinkedList<Token> tokensIn) { tm = new TokenManager(tokensIn); }

    private final TokenManager tm;

    // NEWLINE+
    private void RequireNewLine() throws SyntaxErrorException {
        // it requires at least one NEWLINE
        tm.require(Token.TokenTypes.NEWLINE);

        while (tm.matchAndRemove(Token.TokenTypes.NEWLINE).isPresent()) {
            // it consumes extra NEWLINE tokens
        }
    }

    // Parser 4's required pieces
    // Program = (NEWLINE | TypeDef | Method)+

    public Optional <Program> program() throws SyntaxErrorException {
        Program p = new Program();

        while (!tm.isAtEnd()) {

            // it skips NEWLINE*
            if (tm.matchAndRemove(Token.TokenTypes.NEWLINE).isPresent()) {
                continue;
            }

            // it tries TypeDef
            Optional<TypeDef> td = TypeDef();
            if (td.isPresent()) {
                p.typedef.add(td.get());
                continue;
            }

            // it tries Method()
            Optional<Method> m = Method();
            if (m.isPresent()) {
                p.method.add(m.get());
                continue;
            }

            // otherwise -> it throw SyntaxErrorException
            throw new SyntaxErrorException(
                    "expected NEWLINE, TypeDef, or Method",
                    tm.getCurrentLine(),
                    tm.getCurrentColumnNumber()
            );

        }

        return Optional.of(p);
    }

    // TypeDef = ("A" | "An") IDENTIFIER "is" the NEWLINE+ INDENT Field+ DEDENT NEWLINE
    private Optional<TypeDef> TypeDef() throws SyntaxErrorException {
        Optional<Token> first = tm.peek();
        if (first.isEmpty()) {
            return Optional.empty();
        }

        if (first.get().Type != Token.TokenTypes.A && first.get().Type != Token.TokenTypes.AN) {
            return Optional.empty();
        }

        // it consumes both A/An
        tm.matchAndRemove(Token.TokenTypes.A);
        tm.matchAndRemove(Token.TokenTypes.AN);

        Token nameTok = tm.require(Token.TokenTypes.IDENTIFIER);
        tm.require(Token.TokenTypes.IS);

        RequireNewLine();
        tm.require(Token.TokenTypes.INDENT);

        TypeDef td = new TypeDef();
        td.name = nameTok.Value.orElse("");

        // Field+ (must have at least one of them)
        Optional<Field> f = Field();
        if (f.isEmpty()) {
            throw new SyntaxErrorException(
                    "TypeDef must contain at least one field",
                    tm.getCurrentLine(),
                    tm.getCurrentColumnNumber()
            );
        }

        while (f.isPresent()) {
            td.field.add(f.get()); // TypeDef has the "field" list (lowercase)
            f = Field();
        }

        tm.require(Token.TokenTypes.DEDENT);

        // NEWLINE*
        while (tm.matchAndRemove(Token.TokenTypes.NEWLINE).isPresent()) {
            // this keeps the consuming extra NEWLINE tokens
        }
        return Optional.of(td);
    }

    // Field = IDENTIFIER IDENTIFIER NEWLINE+
    private Optional<Field> Field() throws SyntaxErrorException {
        if (!tm.nextTwoTokensMatch(Token.TokenTypes.IDENTIFIER, Token.TokenTypes.IDENTIFIER)) {
            return Optional.empty();
        }

        Token typeTok = tm.require(Token.TokenTypes.IDENTIFIER);
        Token nameTok = tm.require(Token.TokenTypes.IDENTIFIER);

        RequireNewLine();

        Field f = new Field();
        f.type = typeTok.Value.orElse("");
        f.name = nameTok.Value.orElse("");
        return Optional.of(f);

    }

    private Optional<Method> Method() throws SyntaxErrorException {

        if (tm.peek().isEmpty() || tm.peek().get().Type != Token.TokenTypes.TO) {
            return Optional.empty();
        }

        Method m = new Method();

        // it requires TO
        tm.require(Token.TokenTypes.TO);

        // it requires IDENTIFIER -> method name
        Token nameTok = tm.require(Token.TokenTypes.IDENTIFIER);
        m.name = nameTok.Value.orElse("");

        // if A appears
        if (tm.matchAndRemove(Token.TokenTypes.A).isPresent()) {
            Token classTok = tm.require(Token.TokenTypes.IDENTIFIER);
            m.className = Optional.of(classTok.Value.orElse(""));
        }

        // if WITH appears
        if (tm.matchAndRemove(Token.TokenTypes.WITH).isPresent()) {
            m.with = true;

            // the first parameter that's required
            Optional<Parameter> first = Parameter();
            if (first.isEmpty()) {
                throw new SyntaxErrorException(
                        "expected Parameter after WITH",
                        tm.getCurrentLine(),
                        tm.getCurrentColumnNumber()
                );
            }
            m.parameter.add(first.get());


            // the COMMA parameter
            while (tm.matchAndRemove(Token.TokenTypes.COMMA).isPresent()) {
                Optional<Parameter> more = Parameter();
                if (more.isEmpty()) {
                    throw new SyntaxErrorException(
                            "expected Parameter after COMMA",
                            tm.getCurrentLine(),
                            tm.getCurrentColumnNumber()
                    );
                }
                m.parameter.add(more.get());
            }
        } else {
            m.with = false;
        }
        RequireNewLine();
        m.statementblock = StatementBlock();

        return Optional.of(m);

    }

    private Optional<Parameter> Parameter() throws SyntaxErrorException {

        if (tm.peek().isEmpty() || tm.peek().get().Type != Token.TokenTypes.IDENTIFIER) {
            return Optional.empty();
        }

        Parameter p = new Parameter();

        // it requires IDENTIFIER -> the paramType
        Token typeTok = tm.require(Token.TokenTypes.IDENTIFIER);
        p.paramType = typeTok.Value.orElse("");
        p.named = false;
        p.nameOverride = Optional.empty();

        // if NAMED appears
        if (tm.matchAndRemove(Token.TokenTypes.NAMED).isPresent()) {
            p.named = true;
            Token nameTok = tm.require(Token.TokenTypes.IDENTIFIER);
            p.nameOverride = Optional.of(nameTok.Value.orElse(""));
        }

        return Optional.of(p);
    }

    private StatementBlock StatementBlock() throws SyntaxErrorException {
        StatementBlock sb = new StatementBlock();

        // it requires INDENT
        tm.require(Token.TokenTypes.INDENT);

        // it parse first Statement()
        Optional<Statement> s = Statement();
        if (s.isEmpty()) {
            throw new SyntaxErrorException(
                    "expected at least one statement in block",
                    tm.getCurrentLine(),
                    tm.getCurrentColumnNumber()
            );
        }

        // while Statement() present -> sb.statement.add()
        while (s.isPresent()) {
            sb.statement.add(s.get());
            s = Statement();
        }

        // it requires DEDENT
        tm.require(Token.TokenTypes.DEDENT);
        return sb;
    }

    private Optional<If> If() throws SyntaxErrorException {

        // the IF must start with IF token
        if (tm.peek().isEmpty() || tm.peek().get().Type != Token.TokenTypes.IF) {
            return Optional.empty();
        }

        tm.require(Token.TokenTypes.IF);

        // the parse condition
        Optional<BoolExpTerm> cond = BoolExpTerm();
        if (cond.isEmpty()) {
            throw new SyntaxErrorException(
                    "expected BoolExpTerm after IF",
                    tm.getCurrentLine(),
                    tm.getCurrentColumnNumber()
            );
        }

        // the newline(s) before block
        RequireNewLine();

        If node = new If();
        node.boolexpterm = cond.get();
        node.statementblock = StatementBlock();

        // the optional else
        if (tm.matchAndRemove(Token.TokenTypes.ELSE).isPresent()) {
            node.$else = true;
            RequireNewLine();
            node.falseCase = Optional.of(StatementBlock());
        } else {
            node.$else = false;
            node.falseCase = Optional.empty();
        }
        return Optional.of(node);
    }

    private Optional<Loop> Loop() throws SyntaxErrorException {

        // the Loop must start with the Loop token
        if (tm.peek().isEmpty() || tm.peek().get().Type != Token.TokenTypes.LOOP) {
            return Optional.empty();
        }

        tm.require(Token.TokenTypes.LOOP);

        // the parse condition
        Optional<BoolExpTerm> cond = BoolExpTerm();
        if (cond.isEmpty()) {
            throw new SyntaxErrorException(
                    "expected BoolExpTerm after LOOP",
                    tm.getCurrentLine(),
                    tm.getCurrentColumnNumber()
            );
        }

        // the newline(s) before block
        RequireNewLine();

        Loop node = new Loop();
        node.boolexpterm = cond.get();
        node.statementblock = StatementBlock();

        return Optional.of(node);
    }

    private Optional<Statement> Statement() throws SyntaxErrorException {

        Optional<Set> set = Set();
        if (set.isPresent()) {
            Statement st = new Statement();
            st.set = set;
            return Optional.of(st);
        }

        Optional<Make> make = Make();
        if (make.isPresent()) {
            Statement st = new Statement();
            st.make = make;
            return Optional.of(st);
        }

        Optional<If> iff = If();
        if (iff.isPresent()) {
            Statement st = new Statement();
            st.$if = iff;
            return Optional.of(st);
        }

        Optional<Loop> loop = Loop();
        if (loop.isPresent()) {
            Statement st = new Statement();
            st.loop = loop;
            return Optional.of(st);
        }

        Optional<FunctionCall> fc = FunctionCall();
        if (fc.isPresent()) {
            Statement st = new Statement();
            st.functioncall = fc;
            return Optional.of(st);
        }

        return Optional.empty();
    }

    private Optional<VariableReference> VariableReference() throws SyntaxErrorException {

        if (tm.peek().isEmpty() || tm.peek().get().Type != Token.TokenTypes.IDENTIFIER) {
            return Optional.empty();
        }

        VariableReference vr = new VariableReference();

        Token nameTok = tm.require(Token.TokenTypes.IDENTIFIER);
        vr.name = nameTok.Value.orElse("");

        // if OF appears

        if (tm.matchAndRemove(Token.TokenTypes.OF).isPresent()) {
            vr.of = true;

            Token objTok = tm.require(Token.TokenTypes.IDENTIFIER);
            vr.$object = Optional.of(objTok.Value.orElse(""));
        } else {
            vr.of = false;
            vr.$object = Optional.empty(); // for safe purposes
        }
        return Optional.of(vr);
    }

    private Optional<Set> Set() throws SyntaxErrorException {

        if (tm.peek().isEmpty() || tm.peek().get().Type != Token.TokenTypes.SET) {
            return Optional.empty();
        }

        // require the SET
        tm.require(Token.TokenTypes.SET);

        Set s = new Set();

        // the parse VariableReference()

        Optional<VariableReference> vr = VariableReference();
        if (vr.isEmpty()) {
            throw new SyntaxErrorException(
                    "expected VariableReference after SET",
                    tm.getCurrentLine(),
                    tm.getCurrentColumnNumber()
            );
        }
        s.variablereference = vr.get();

        // the require TO
        tm.require(Token.TokenTypes.TO);

        // expression stub
        s.expression = Expression();

        RequireNewLine();
        return Optional.of(s);

    }

    private Optional<Make> Make() throws SyntaxErrorException {

        if (tm.peek().isEmpty() || tm.peek().get().Type != Token.TokenTypes.MAKE) {
            return Optional.empty();
        }

        // require the MAKE
        tm.require(Token.TokenTypes.MAKE);

        Make m = new Make();

        Token typeTok = tm.require(Token.TokenTypes.IDENTIFIER);
        m.type = typeTok.Value.orElse("");

        // require the NAMED
        tm.require(Token.TokenTypes.NAMED);

        Token nameTok = tm.require(Token.TokenTypes.IDENTIFIER);
        m.name = nameTok.Value.orElse("");

        RequireNewLine();
        return Optional.of(m);
    }

    // the stubs

    private Factor Factor() throws SyntaxErrorException {
        Factor f = new Factor();

        // the lookahead token
        Optional<Token> t = tm.peek();
        if (t.isEmpty()) {
            throw new SyntaxErrorException("expected factor, found end of input",
                    tm.getCurrentLine(),
                    tm.getCurrentColumnNumber()
            );
        }

        Token tok = t.get();

        // the NUMBER
        if (tok.Type == Token.TokenTypes.NUMBER) {
            Token num = tm.require(Token.TokenTypes.NUMBER);
            f.number = Optional.of(num.Value.orElse(""));
            return f;
        }

        // the STRINGLITERAL
        if (tok.Type == Token.TokenTypes.STRINGLITERAL) {
            Token s = tm.require(Token.TokenTypes.STRINGLITERAL);
            f.stringliteral = Optional.of(s.Value.orElse(""));
            return f;
        }


        // the if CHARACTERLITERAL
        if (tok.Type == Token.TokenTypes.CHARACTERLITERAL) {
            Token c = tm.require(Token.TokenTypes.CHARACTERLITERAL);
            f.characterliteral = Optional.of(c.Value.orElse(""));
            return f;
        }


        // true/false
        if (tok.Type == Token.TokenTypes.TRUE) {
            tm.require(Token.TokenTypes.TRUE);
            f.$true = true;
            return f;
        }

        if (tok.Type == Token.TokenTypes.FALSE) {
            tm.require(Token.TokenTypes.FALSE);
            f.$false = true;
            return f;
        }


        // the ( Expression )
        if (tok.Type == Token.TokenTypes.OPENPAREN) {
            tm.require(Token.TokenTypes.OPENPAREN);
            Expression inside = Expression();
            tm.require(Token.TokenTypes.CLOSEPAREN);
            f.expression = Optional.of(inside);
            return f;
        }


        // VariableReference()
        Optional<VariableReference> vr = VariableReference();
        if (vr.isPresent()) {
            f.variablereference = vr;
            return f;
        }


        throw new SyntaxErrorException(
                "invalid factor",
                tm.getCurrentLine(),
                tm.getCurrentColumnNumber()
        );
    }

    private Term Term() throws SyntaxErrorException {
        Term t = new Term();

        // parse the first Factor
        t.factor.add(Factor());


        // while the next token is either the ASTERISK or SLASH or Percent
        while (true) {
            Optional<Token> look = tm.peek();
            if (look.isEmpty()) break;


            if (look.get().Type == Token.TokenTypes.ASTERISK) {
                tm.require(Token.TokenTypes.ASTERISK);
                t.theasteriskORslashORpercent.add(asteriskORslashORpercent.asterisk);
            } else if (look.get().Type == Token.TokenTypes.SLASH) {
                tm.require(Token.TokenTypes.SLASH);
                t.theasteriskORslashORpercent.add(asteriskORslashORpercent.slash);
            } else if (look.get().Type == Token.TokenTypes.PERCENT) {
                tm.require(Token.TokenTypes.PERCENT);
                t.theasteriskORslashORpercent.add(asteriskORslashORpercent.percent);
            } else {
                break; // no more of these term-operators
            }


            // after consuming the operator, parse another Factor
            t.factor.add(Factor());

        }

        return t;
    }

    private Optional<FunctionCall> FunctionCall() throws SyntaxErrorException {

        // it must start with IDENTIFIER for name
        Optional<Token> first = tm.peek();
        if (first.isEmpty() || first.get().Type != Token.TokenTypes.IDENTIFIER) {
            return Optional.empty();
        }

        FunctionCall fc = new FunctionCall();

        // it requires identifier -> the function name
        Token nameTok = tm.require(Token.TokenTypes.IDENTIFIER);
        fc.name = nameTok.Value.orElse("");

        // only if next token is IDENTIFIER and the token after that is not "with"
        Optional<Token> maybeObj = tm.peek();
        Optional<Token> afterObj = tm.peek(1);

        if (maybeObj.isPresent()
                && maybeObj.get().Type == Token.TokenTypes.IDENTIFIER
                && (afterObj.isEmpty() || afterObj.get().Type != Token.TokenTypes.WITH)) {

            Token objTok = tm.require(Token.TokenTypes.IDENTIFIER);
            fc.obj = Optional.of(objTok.Value.orElse(""));
        }

        // it's optional with params
        if (tm.matchAndRemove(Token.TokenTypes.WITH).isPresent()) {
            fc.parameter.add(Expression());

            while (tm.matchAndRemove(Token.TokenTypes.COMMA).isPresent()) {
                fc.parameter.add(Expression());
            }
        }

        RequireNewLine();
        return Optional.of(fc);

    }

    private Expression Expression() throws SyntaxErrorException {

        Expression e = new Expression();

        // parse first term
        e.term.add(Term());

        // while the next token is either a PLUS or HYPHEN
        while (true) {
            Optional<Token> look = tm.peek();
            if (look.isEmpty()) break;


            if (look.get().Type == Token.TokenTypes.PLUS) {
                tm.require(Token.TokenTypes.PLUS);
                e.theplusORhyphen.add(plusORhyphen.plus);
            } else if (look.get().Type == Token.TokenTypes.HYPHEN) {
                tm.require(Token.TokenTypes.HYPHEN);
                e.theplusORhyphen.add(plusORhyphen.hyphen);
            } else {
                break; // no more of these term-operators
            }

            // after consuming the operator, parse another Term
            e.term.add(Term());

        }


        return e;
    }

    private Optional<BoolExpFactor> BoolExpFactor() throws SyntaxErrorException {
        if (tm.peek().isEmpty()) return Optional.empty();

        Optional<Token> t0 = tm.peek();

        // the case 1: it starts with the IDENTIFIER
        if (t0.isPresent() && t0.get().Type == Token.TokenTypes.IDENTIFIER) {

            Optional<Token> t1 = tm.peek(1);

            // if the next token is arithmetic, this should and must be Expression compare Expression
            boolean arithmeticNext = false;
            if (t1.isPresent()) {
                Token.TokenTypes n = t1.get().Type;
                arithmeticNext = (n == Token.TokenTypes.PLUS
                        || n == Token.TokenTypes.HYPHEN
                        || n == Token.TokenTypes.ASTERISK
                        || n == Token.TokenTypes.SLASH
                        || n == Token.TokenTypes.PERCENT);

            }

            // only treat as the VariableReference if not the arithmetic continuation
            if (!arithmeticNext) {

                // try the VariableReference path
                Optional<VariableReference> vr = VariableReference();
                if (vr.isPresent()) {
                    BoolExpFactor bf = new BoolExpFactor();

                    // if the next is a compare op, it's: (vr compare Expression)
                    Optional<Token> next = tm.peek();
                    if (next.isPresent() && isCompareOp(next.get().Type)) {
                        Token.TokenTypes opType = next.get().Type;
                        tm.require(opType);

                        bf.lhs = Optional.of(wrapVariableReferenceAsExpression(vr.get()));
                        bf.thecompareOps = Optional.of(mapCompareOp(opType));
                        bf.rhs = Optional.of(Expression());
                        return Optional.of(bf);
                    }

                    // otherwise, it would be just a VariableReference as the boolean factor
                    bf.variablereference = Optional.of(vr.get());
                    return Optional.of(bf);

                }
            }
        }

        // the case 2: expression compare expression
        Expression lhs = Expression();

        Optional<Token> opTok = tm.peek();
        if (opTok.isEmpty() || !isCompareOp(opTok.get().Type)) {
            return Optional.empty();
        }

        Token.TokenTypes opType = opTok.get().Type;
        tm.require(opType);

        BoolExpFactor bf = new BoolExpFactor();
        bf.lhs = Optional.of(lhs);
        bf.thecompareOps = Optional.of(mapCompareOp(opType));
        bf.rhs = Optional.of(Expression());

        return Optional.of(bf);
    }



    // BoolExpTerm = BoolExpFactor (( "and" | "or") BoolExpTerm)* or "not" BoolExpTerm
    private Optional<BoolExpTerm> BoolExpTerm() throws SyntaxErrorException {

        Optional<Token> look = tm.peek();
        if (look.isEmpty()) return Optional.empty();


        // the NOT form: "not" BoolExpTerm
        if (look.get().Type == Token.TokenTypes.NOT) {
            tm.require(Token.TokenTypes.NOT);

            BoolExpTerm bt = new BoolExpTerm();
            bt.not = true;

            Optional<BoolExpTerm> nested = BoolExpTerm();
            if (nested.isEmpty()) {
                throw new SyntaxErrorException(
                        "expected BoolExpTerm after 'not'",
                        tm.getCurrentLine(),
                        tm.getCurrentColumnNumber()
                );
            }

            bt.notTerm = Optional.of(nested.get());
            return Optional.of(bt);

        }

        // the Normal form: BoolExpFactor ( (and/or) BoolExpTerm )*
        Optional<BoolExpFactor> f = BoolExpFactor();
        if (f.isEmpty()) return Optional.empty();

        BoolExpTerm t = new BoolExpTerm();
        t.not = false;
        t.notTerm = Optional.empty();
        t.boolexpfactor = Optional.of(f.get());

        while (true) {
            Optional<Token> op = tm.peek();
            if (op.isEmpty()) break;

            if (op.get().Type == Token.TokenTypes.AND) {
                tm.require(Token.TokenTypes.AND);
                t.theandORor.add(andORor.and);

            } else if (op.get().Type == Token.TokenTypes.OR) {
                tm.require(Token.TokenTypes.OR);
                t.theandORor.add(andORor.or);
            } else {
                break; // no more of the boolean chaining
            }

            Optional<BoolExpTerm> rhsTerm = BoolExpTerm();
            if (rhsTerm.isEmpty()) {
                throw new SyntaxErrorException(
                        "expected BoolExpTerm after and/or",
                        tm.getCurrentLine(),
                        tm.getCurrentColumnNumber()
                );
            }

            t.boolexpterm.add(rhsTerm.get());

        }

        return Optional.of(t);

    }

    // the purpose of these two helpers is to prevent messy code, avoid duplication,
    // reduce the amount of bugs, and most importantly, to keep the parser well-focused
    // on grammar instead of the token mapping logic.

    private boolean isCompareOp(Token.TokenTypes type) {
        return type == Token.TokenTypes.DOUBLEEQUAL
                || type == Token.TokenTypes.NOTEQUAL
                || type == Token.TokenTypes.LESSTHAN
                || type == Token.TokenTypes.GREATERTHAN
                || type == Token.TokenTypes.LESSTHANEQUAL
                || type == Token.TokenTypes.GREATERTHANEQUAL;
    }

    private compareOps mapCompareOp(Token.TokenTypes type) throws SyntaxErrorException {
        return switch (type) {
            case DOUBLEEQUAL -> compareOps.doubleequal;
            case NOTEQUAL -> compareOps.notequal;
            case LESSTHAN -> compareOps.lessthan;
            case GREATERTHAN -> compareOps.greaterthan;
            case LESSTHANEQUAL -> compareOps.lessthanequal;
            case GREATERTHANEQUAL -> compareOps.greaterthanequal;
            default -> throw new SyntaxErrorException(
                    "expected comparison operator",
                    tm.getCurrentLine(),
                    tm.getCurrentColumnNumber()
            );

        };

    }

    private Expression wrapVariableReferenceAsExpression(VariableReference vr)  {
        // it builds factor -> Term -> Expression
        Factor f = new Factor();
        f.variablereference = Optional.of(vr);

        Term termNode = new Term();
        termNode.factor.add(f);

        Expression expr = new Expression();
        expr.term.add(termNode);

        return expr;
    }

}

